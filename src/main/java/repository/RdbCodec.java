package repository;

import ds.Pair;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class RdbCodec {
    private static final byte[] MAGIC = "REDIS".getBytes(StandardCharsets.US_ASCII);
    private static final int RDB_VERSION = 11;
    private static final int RDB_TYPE_STRING = 0;
    private static final int RDB_TYPE_LIST = 1;
    private static final int RDB_TYPE_ZSET = 3;
    private static final int RDB_TYPE_HASH = 4;
    private static final int RDB_TYPE_ZSET_2 = 5;
    private static final int RDB_TYPE_STREAM = 10;
    private static final int RDB_TYPE_HASH_LISTPACK = 16;
    private static final int RDB_TYPE_ZSET_LISTPACK = 17;
    private static final int RDB_TYPE_LIST_QUICKLIST_2 = 18;
    private static final int MAX_SUPPORTED_VERSION = 17;
    private static final int RDB_OPCODE_EXPIRETIME_MS = 0xFC;
    private static final int RDB_OPCODE_EXPIRETIME = 0xFD;
    private static final int RDB_OPCODE_SELECTDB = 0xFE;
    private static final int RDB_OPCODE_EOF = 0xFF;
    private static final int RDB_OPCODE_RESIZEDB = 0xFB;
    private static final int RDB_OPCODE_AUX = 0xFA;
    private static final int RDB_OPCODE_FREQ = 0xF9;
    private static final int RDB_OPCODE_IDLE = 0xF8;
    private static final long CRC64_POLYNOMIAL = 0x95AC9329AC4BC9B5L;
    private static final long[] CRC64_TABLE = createCrc64Table();

    private RdbCodec() {}

    public static byte[] encode(StorageSnapshot<String, String> snapshot) throws IOException {
        List<RdbEntry> entries = collectEntries(snapshot);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream output = new DataOutputStream(bytes);

        output.write(MAGIC);
        output.write(String.format("%04d", RDB_VERSION).getBytes(StandardCharsets.US_ASCII));
        output.writeByte(RDB_OPCODE_SELECTDB);
        writeLength(output, 0);
        output.writeByte(RDB_OPCODE_RESIZEDB);
        writeLength(output, entries.size());
        writeLength(output, entries.stream().filter(entry -> entry.expiryMillis != null).count());

        for (RdbEntry entry : entries) {
            if (entry.expiryMillis != null) {
                output.writeByte(RDB_OPCODE_EXPIRETIME_MS);
                writeLongLittleEndian(output, entry.expiryMillis);
            }
            output.writeByte(entry.type);
            writeString(output, entry.key);
            writeEntryValue(output, entry);
        }

        output.writeByte(RDB_OPCODE_EOF);
        output.flush();
        writeLongLittleEndian(output, crc64(bytes.toByteArray()));
        return bytes.toByteArray();
    }

    public static StorageSnapshot<String, String> decode(byte[] rdb) throws IOException {
        if (rdb == null || rdb.length < MAGIC.length + 4 + 1 + Long.BYTES) {
            throw new IOException("RDB file is truncated");
        }

        int contentLength = rdb.length - Long.BYTES;
        long storedChecksum = readLongLittleEndian(rdb, contentLength);
        if (storedChecksum != 0 && crc64(rdb, 0, contentLength) != storedChecksum) {
            throw new IOException("RDB checksum mismatch");
        }

        DataInputStream input = new DataInputStream(new ByteArrayInputStream(rdb, 0, contentLength));
        byte[] magic = new byte[MAGIC.length];
        input.readFully(magic);
        if (!java.util.Arrays.equals(MAGIC, magic)) {
            throw new IOException("Invalid RDB signature");
        }

        byte[] versionBytes = new byte[4];
        input.readFully(versionBytes);
        int version;
        for (byte versionByte : versionBytes) {
            if (versionByte < '0' || versionByte > '9') {
                throw new IOException("Invalid RDB version");
            }
        }
        try {
            version = Integer.parseInt(new String(versionBytes, StandardCharsets.US_ASCII));
        } catch (NumberFormatException e) {
            throw new IOException("Invalid RDB version", e);
        }
        if (version < 5 || version > MAX_SUPPORTED_VERSION) {
            throw new IOException("Unsupported RDB version: " + version);
        }

        InMemoryStorage<String, String> storage = new InMemoryStorage<>();
        Set<String> keys = new HashSet<>();
        Long expiryMillis = null;
        while (input.available() > 0) {
            int opcode = input.readUnsignedByte();
            switch (opcode) {
                case RDB_OPCODE_EOF -> {
                    if (input.available() != 0) {
                        throw new IOException("Unexpected data after RDB EOF");
                    }
                    return storage.saveSnapshot();
                }
                case RDB_OPCODE_AUX -> {
                    readString(input);
                    readString(input);
                }
                case RDB_OPCODE_SELECTDB -> {
                    long database = readPlainLength(input);
                    if (database != 0) {
                        throw new IOException("RDB databases other than DB 0 are unsupported");
                    }
                }
                case RDB_OPCODE_RESIZEDB -> {
                    readPlainLength(input);
                    readPlainLength(input);
                }
                case RDB_OPCODE_EXPIRETIME_MS -> expiryMillis = readLongLittleEndian(input);
                case RDB_OPCODE_EXPIRETIME -> {
                    try {
                        expiryMillis = Math.multiplyExact(readUnsignedIntLittleEndian(input), 1000L);
                    } catch (ArithmeticException e) {
                        throw new IOException("RDB expiration time is out of range", e);
                    }
                }
                case RDB_OPCODE_IDLE -> readPlainLength(input);
                case RDB_OPCODE_FREQ -> input.readUnsignedByte();
                default -> {
                    String key = readString(input);
                    if (!keys.add(key)) {
                        throw new IOException("Duplicate key in RDB file: " + key);
                    }
                    readEntryValue(input, storage, opcode, key, expiryMillis);
                    expiryMillis = null;
                }
            }
        }
        throw new IOException("RDB file is missing the EOF opcode");
    }

    private static List<RdbEntry> collectEntries(StorageSnapshot<String, String> snapshot)
            throws IOException {
        List<RdbEntry> entries = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        long now = System.currentTimeMillis();

        for (Map.Entry<String, Pair<String, Long>> entry : snapshot.stringValues().entrySet()) {
            Pair<String, Long> value = entry.getValue();
            Long expiryMillis = value.getValue();
            if (expiryMillis != null && expiryMillis <= now) {
                continue;
            }
            if (expiryMillis != null && expiryMillis == Long.MAX_VALUE) {
                expiryMillis = null; // sentinel for "no expiry", not a real expiry time
            }
            addEntry(entries, keys, new RdbEntry(
                    requireString(entry.getKey(), "key"),
                    expiryMillis,
                    RDB_TYPE_STRING,
                    requireString(value.getKey(), "string value")));
        }

        for (Map.Entry<String, List<String>> entry : snapshot.lists().entrySet()) {
            if (entry.getValue().isEmpty()) continue;
            Long expiryMillis = expiryAt(snapshot, entry.getKey(), now);
            if (expiryMillis != null && expiryMillis <= now) {
                continue;
            }
            addEntry(entries, keys, new RdbEntry(
                    requireString(entry.getKey(), "key"),
                    expiryMillis,
                    RDB_TYPE_LIST,
                    entry.getValue()));
        }

        for (Map.Entry<String, Map<String, String>> entry : snapshot.hashes().entrySet()) {
            if (entry.getValue().isEmpty()) continue;
            Long expiryMillis = expiryAt(snapshot, entry.getKey(), now);
            if (expiryMillis != null && expiryMillis <= now) {
                continue;
            }
            addEntry(entries, keys, new RdbEntry(
                    requireString(entry.getKey(), "key"),
                    expiryMillis,
                    RDB_TYPE_HASH,
                    entry.getValue()));
        }

        for (Map.Entry<String, Map<String, Double>> entry : snapshot.sortedSets().entrySet()) {
            if (entry.getValue().isEmpty()) continue;
            Long expiryMillis = expiryAt(snapshot, entry.getKey(), now);
            if (expiryMillis != null && expiryMillis <= now) {
                continue;
            }
            addEntry(entries, keys, new RdbEntry(
                    requireString(entry.getKey(), "key"),
                    expiryMillis,
                    RDB_TYPE_ZSET_2,
                    entry.getValue()));
        }

        for (Map.Entry<String, List<StorageSnapshot.StreamEntry<String, String>>> entry
                : snapshot.streams().entrySet()) {
            if (entry.getValue().isEmpty()) continue;
            Long expiryMillis = expiryAt(snapshot, entry.getKey(), now);
            if (expiryMillis != null && expiryMillis <= now) {
                continue;
            }
            addEntry(entries, keys, new RdbEntry(
                    requireString(entry.getKey(), "key"),
                    expiryMillis,
                    RDB_TYPE_STREAM,
                    entry.getValue()));
        }
        return entries;
    }

    private static Long expiryAt(
            StorageSnapshot<String, String> snapshot,
            String key,
            long now) {
        Long expiryMillis = snapshot.expiries().get(key);
        if (expiryMillis == null || expiryMillis == Long.MAX_VALUE) {
            return null;
        }
        return expiryMillis <= now ? expiryMillis : expiryMillis;
    }

    private static void addEntry(List<RdbEntry> entries, Set<String> keys, RdbEntry entry)
            throws IOException {
        if (!keys.add(entry.key)) {
            throw new IOException("RDB cannot encode duplicate key types: " + entry.key);
        }
        entries.add(entry);
    }

    private static String requireString(String value, String description) throws IOException {
        if (value == null) {
            throw new IOException("RDB cannot encode a null " + description);
        }
        return value;
    }

    @SuppressWarnings("unchecked")
    private static void writeEntryValue(DataOutputStream output, RdbEntry entry) throws IOException {
        switch (entry.type) {
            case RDB_TYPE_STRING -> writeString(output, (String) entry.value);
            case RDB_TYPE_LIST -> {
                List<String> values = (List<String>) entry.value;
                writeLength(output, values.size());
                for (String value : values) {
                    writeString(output, requireString(value, "list element"));
                }
            }
            case RDB_TYPE_HASH -> {
                Map<String, String> values = (Map<String, String>) entry.value;
                writeLength(output, values.size());
                for (Map.Entry<String, String> field : values.entrySet()) {
                    writeString(output, requireString(field.getKey(), "hash field"));
                    writeString(output, requireString(field.getValue(), "hash value"));
                }
            }
            case RDB_TYPE_ZSET_2 -> {
                Map<String, Double> values = (Map<String, Double>) entry.value;
                writeLength(output, values.size());
                for (Map.Entry<String, Double> member : values.entrySet()) {
                    writeString(output, requireString(member.getKey(), "sorted-set member"));
                    Double score = member.getValue();
                    if (score == null || score.isNaN()) {
                        throw new IOException("RDB cannot encode a null or NaN sorted-set score");
                    }
                    writeLongLittleEndian(output, Double.doubleToRawLongBits(score));
                }
            }
            case RDB_TYPE_STREAM -> {
                List<StorageSnapshot.StreamEntry<String, String>> values =
                        (List<StorageSnapshot.StreamEntry<String, String>>) entry.value;
                writeLength(output, values.size());
                for (StorageSnapshot.StreamEntry<String, String> streamEntry : values) {
                    writeString(output, requireString(streamEntry.entryId(), "stream entry ID"));
                    writeLength(output, streamEntry.values().size());
                    for (Pair<String, String> fieldValue : streamEntry.values()) {
                        writeString(output, requireString(fieldValue.getKey(), "stream field"));
                        writeString(output, requireString(fieldValue.getValue(), "stream value"));
                    }
                }
            }
            default -> throw new IOException("Unsupported RDB type: " + entry.type);
        }
    }

    private static void readEntryValue(
            DataInputStream input,
            InMemoryStorage<String, String> storage,
            int type,
            String key,
            Long expiryMillis) throws IOException {
        boolean expired = expiryMillis != null && expiryMillis <= System.currentTimeMillis();
        switch (type) {
            case RDB_TYPE_STRING -> {
                String value = readString(input);
                if (!expired) {
                    // Long.MAX_VALUE is the no-expiry sentinel written by older files; converting
                    // it to a TTL overflows (now + (MAX - now)) and makes the key look expired.
                    Long ttlMillis = expiryMillis == null || expiryMillis == Long.MAX_VALUE
                            ? null : expiryMillis - System.currentTimeMillis();
                    storage.set(key, value, ttlMillis);
                }
            }
            case RDB_TYPE_LIST -> {
                int count = readCollectionLength(input);
                List<String> values = new ArrayList<>();
                for (int i = 0; i < count; i++) {
                    values.add(readString(input));
                }
                if (!expired) {
                    storage.rPush(key, values);
                    applyExpiry(storage, key, expiryMillis);
                }
            }
            case RDB_TYPE_HASH -> {
                int count = readCollectionLength(input);
                List<Pair<String, String>> fields = new ArrayList<>();
                for (int i = 0; i < count; i++) {
                    fields.add(new Pair<>(readString(input), readString(input)));
                }
                if (!expired) {
                    storage.hSet(key, fields);
                    applyExpiry(storage, key, expiryMillis);
                }
            }
            case RDB_TYPE_ZSET -> {
                int count = readCollectionLength(input);
                for (int i = 0; i < count; i++) {
                    String member = readString(input);
                    double score = readLegacyScore(input);
                    if (Double.isNaN(score)) {
                        throw new IOException("RDB contains a NaN sorted-set score");
                    }
                    if (!expired) {
                        storage.zAdd(key, member, score);
                    }
                }
                if (!expired) {
                    applyExpiry(storage, key, expiryMillis);
                }
            }
            case RDB_TYPE_ZSET_2 -> {
                int count = readCollectionLength(input);
                for (int i = 0; i < count; i++) {
                    String member = readString(input);
                    double score = Double.longBitsToDouble(readLongLittleEndian(input));
                    if (Double.isNaN(score)) {
                        throw new IOException("RDB contains a NaN sorted-set score");
                    }
                    if (!expired) {
                        storage.zAdd(key, member, score);
                    }
                }
                if (!expired) {
                    applyExpiry(storage, key, expiryMillis);
                }
            }
            case RDB_TYPE_STREAM -> {
                int count = readCollectionLength(input);
                for (int i = 0; i < count; i++) {
                    String paddedEntryId = readString(input);
                    if (paddedEntryId.length() != 32) {
                        throw new IOException("RDB contains an invalid stream entry ID");
                    }
                    long millis;
                    long sequence;
                    try {
                        millis = Long.parseLong(paddedEntryId.substring(0, 16));
                        sequence = Long.parseLong(paddedEntryId.substring(16));
                    } catch (NumberFormatException e) {
                        throw new IOException("RDB contains an invalid stream entry ID", e);
                    }
                    String entryId = millis + "-" + sequence;
                    int fieldCount = readCollectionLength(input);
                    List<Pair<String, String>> fields = new ArrayList<>();
                    for (int j = 0; j < fieldCount; j++) {
                        fields.add(new Pair<>(readString(input), readString(input)));
                    }
                    if (!expired) {
                        storage.xAdd(key, entryId, fields);
                    }
                }
                if (!expired) {
                    applyExpiry(storage, key, expiryMillis);
                }
            }
            case RDB_TYPE_HASH_LISTPACK -> {
                List<String> entries = readListpack(input);
                if (entries.size() % 2 != 0) {
                    throw new IOException("RDB hash listpack has an odd number of entries");
                }
                if (!expired) {
                    List<Pair<String, String>> fields = new ArrayList<>();
                    for (int i = 0; i < entries.size(); i += 2) {
                        fields.add(new Pair<>(entries.get(i), entries.get(i + 1)));
                    }
                    storage.hSet(key, fields);
                    applyExpiry(storage, key, expiryMillis);
                }
            }
            case RDB_TYPE_ZSET_LISTPACK -> {
                List<String> entries = readListpack(input);
                if (entries.size() % 2 != 0) {
                    throw new IOException("RDB zset listpack has an odd number of entries");
                }
                for (int i = 0; i < entries.size(); i += 2) {
                    double score = parseListpackScore(entries.get(i + 1));
                    if (!expired) {
                        storage.zAdd(key, entries.get(i), score);
                    }
                }
                if (!expired) {
                    applyExpiry(storage, key, expiryMillis);
                }
            }
            case RDB_TYPE_LIST_QUICKLIST_2 -> {
                long nodes = readPlainLength(input);
                if (nodes < 0 || nodes > 1_000_000) {
                    throw new IOException("RDB quicklist node count is out of range: " + nodes);
                }
                List<String> values = new ArrayList<>();
                for (long n = 0; n < nodes; n++) {
                    long container = readPlainLength(input);
                    if (container == 1) { // plain node: one element
                        values.add(readString(input));
                    } else if (container == 2) { // packed node: listpack blob
                        values.addAll(readListpack(input));
                    } else {
                        throw new IOException("RDB quicklist node container is unsupported: " + container);
                    }
                }
                if (!expired) {
                    storage.rPush(key, values);
                    applyExpiry(storage, key, expiryMillis);
                }
            }
            default -> throw new IOException("Unsupported RDB object type: " + type);
        }
    }

    private static double parseListpackScore(String text) throws IOException {
        return switch (text) {
            case "inf", "+inf", "Infinity" -> Double.POSITIVE_INFINITY;
            case "-inf", "-Infinity" -> Double.NEGATIVE_INFINITY;
            default -> {
                try {
                    yield Double.parseDouble(text);
                } catch (NumberFormatException e) {
                    throw new IOException("Invalid sorted-set score in RDB listpack: " + text, e);
                }
            }
        };
    }

    /** Reads a length-prefixed raw (possibly LZF-compressed) RDB string as bytes. */
    private static byte[] readRawStringBytes(DataInputStream input) throws IOException {
        Length length = readLength(input);
        if (!length.encoded) {
            return readBytes(input, checkedLength(length.value));
        }
        if (length.value == 3) {
            int compressedLength = checkedLength(readPlainLength(input));
            int uncompressedLength = checkedLength(readPlainLength(input));
            return decompressLzf(readBytes(input, compressedLength), uncompressedLength);
        }
        throw new IOException("Unexpected encoded RDB string for a packed container");
    }

    private static List<String> readListpack(DataInputStream input) throws IOException {
        byte[] blob = readRawStringBytes(input);
        return parseListpack(blob);
    }

    /** Minimal Redis listpack reader: entries until the 0xFF terminator byte. */
    static List<String> parseListpack(byte[] blob) throws IOException {
        if (blob.length < 7) {
            throw new IOException("RDB listpack is truncated");
        }
        int[] pos = {6}; // skip 4-byte total length and 2-byte element count
        List<String> entries = new ArrayList<>();
        while (true) {
            if (pos[0] >= blob.length) {
                throw new IOException("RDB listpack is missing its terminator");
            }
            int encoding = blob[pos[0]++] & 0xFF;
            if (encoding == 0xFF) {
                break;
            }
            String entry;
            if ((encoding & 0x80) == 0) {
                entry = Integer.toString(encoding & 0x7F);
            } else if ((encoding & 0xC0) == 0x80) {
                entry = readListpackString(blob, pos, encoding & 0x3F);
            } else if ((encoding & 0xE0) == 0xC0) {
                int value = ((encoding & 0x1F) << 8) | nextListpackByte(blob, pos);
                if ((value & 0x1000) != 0) value -= 0x2000;
                entry = Integer.toString(value);
            } else if ((encoding & 0xF0) == 0xE0) {
                int length = ((encoding & 0x0F) << 8) | nextListpackByte(blob, pos);
                entry = readListpackString(blob, pos, length);
            } else {
                entry = switch (encoding) {
                    case 0xF0 -> readListpackString(blob, pos, checkedLength(readListpackIntLE(blob, pos, 4)));
                    case 0xF1 -> Long.toString(readListpackIntLE(blob, pos, 2));
                    case 0xF2 -> Long.toString(readListpackIntLE(blob, pos, 3));
                    case 0xF3 -> Long.toString(readListpackIntLE(blob, pos, 4));
                    case 0xF4 -> Long.toString(readListpackIntLE(blob, pos, 8));
                    default -> throw new IOException("Unknown RDB listpack encoding: " + encoding);
                };
            }
            entries.add(entry);
            // Skip the backlen suffix: 7-bit groups, high bit set except the last byte.
            int backlen;
            do {
                backlen = nextListpackByte(blob, pos);
            } while ((backlen & 0x80) != 0);
        }
        return entries;
    }

    private static String readListpackString(byte[] blob, int[] pos, int length) throws IOException {
        if (length < 0 || pos[0] + length > blob.length) {
            throw new IOException("RDB listpack string is truncated");
        }
        String value = new String(blob, pos[0], length, StandardCharsets.UTF_8);
        pos[0] += length;
        return value;
    }

    private static int nextListpackByte(byte[] blob, int[] pos) throws IOException {
        if (pos[0] >= blob.length) {
            throw new IOException("RDB listpack is truncated");
        }
        return blob[pos[0]++] & 0xFF;
    }

    private static long readListpackIntLE(byte[] blob, int[] pos, int bytes) throws IOException {
        long value = 0;
        for (int i = 0; i < bytes; i++) {
            value |= (long) nextListpackByte(blob, pos) << (i * 8);
        }
        int shift = 64 - bytes * 8;
        return (value << shift) >> shift; // sign-extend
    }

    private static void applyExpiry(
            InMemoryStorage<String, String> storage,
            String key,
            Long expiryMillis) {
        if (expiryMillis == null || expiryMillis == Long.MAX_VALUE) {
            return;
        }
        long remainingMillis = expiryMillis - System.currentTimeMillis();
        if (remainingMillis > 0) {
            storage.expire(key, remainingMillis);
        }
    }

    private static double readLegacyScore(DataInputStream input) throws IOException {
        int length = input.readUnsignedByte();
        if (length == 253) {
            return Double.NaN;
        }
        if (length == 254) {
            return Double.POSITIVE_INFINITY;
        }
        if (length == 255) {
            return Double.NEGATIVE_INFINITY;
        }
        byte[] score = readBytes(input, length);
        try {
            return Double.parseDouble(new String(score, StandardCharsets.US_ASCII));
        } catch (NumberFormatException e) {
            throw new IOException("Invalid legacy sorted-set score", e);
        }
    }

    private static String readString(DataInputStream input) throws IOException {
        Length length = readLength(input);
        if (!length.encoded) {
            return new String(readBytes(input, checkedLength(length.value)), StandardCharsets.UTF_8);
        }
        return switch ((int) length.value) {
            case 0 -> Byte.toString(input.readByte());
            case 1 -> Short.toString(readShortLittleEndian(input));
            case 2 -> Integer.toString(readIntLittleEndian(input));
            case 3 -> {
                int compressedLength = checkedLength(readPlainLength(input));
                int uncompressedLength = checkedLength(readPlainLength(input));
                byte[] compressed = readBytes(input, compressedLength);
                yield new String(decompressLzf(compressed, uncompressedLength), StandardCharsets.UTF_8);
            }
            default -> throw new IOException("Unknown RDB string encoding: " + length.value);
        };
    }

    private static int readCollectionLength(DataInputStream input) throws IOException {
        int count = checkedLength(readPlainLength(input));
        if (count > input.available()) {
            throw new IOException("RDB collection length exceeds remaining input");
        }
        return count;
    }

    private static long readPlainLength(DataInputStream input) throws IOException {
        Length length = readLength(input);
        if (length.encoded) {
            throw new IOException("Unexpected encoded RDB length");
        }
        return length.value;
    }

    private static Length readLength(DataInputStream input) throws IOException {
        int first = input.readUnsignedByte();
        return switch (first >>> 6) {
            case 0 -> new Length(first & 0x3F, false);
            case 1 -> new Length(((first & 0x3F) << 8) | input.readUnsignedByte(), false);
            case 2 -> {
                if (first == 0x80) {
                    yield new Length(Integer.toUnsignedLong(input.readInt()), false);
                }
                if (first == 0x81) {
                    yield new Length(readLongLittleEndian(input), false);
                }
                throw new IOException("Unknown RDB length encoding: " + first);
            }
            default -> new Length(first & 0x3F, true);
        };
    }

    private static int checkedLength(long length) throws IOException {
        if (length < 0 || length > Integer.MAX_VALUE) {
            throw new IOException("RDB length is out of range: " + length);
        }
        return (int) length;
    }

    private static byte[] readBytes(DataInputStream input, int length) throws IOException {
        if (length > input.available()) {
            throw new EOFException("RDB string is truncated");
        }
        byte[] bytes = new byte[length];
        input.readFully(bytes);
        return bytes;
    }

    private static byte[] decompressLzf(byte[] input, int outputLength) throws IOException {
        byte[] output = new byte[outputLength];
        int inputOffset = 0;
        int outputOffset = 0;
        while (inputOffset < input.length) {
            int control = input[inputOffset++] & 0xFF;
            if (control < 32) {
                int length = control + 1;
                if (length > input.length - inputOffset || length > output.length - outputOffset) {
                    throw new IOException("Invalid LZF literal run");
                }
                System.arraycopy(input, inputOffset, output, outputOffset, length);
                inputOffset += length;
                outputOffset += length;
            } else {
                int length = control >>> 5;
                int reference = outputOffset - ((control & 0x1F) << 8) - 1;
                if (length == 7) {
                    if (inputOffset >= input.length) {
                        throw new IOException("Truncated LZF back-reference");
                    }
                    length += input[inputOffset++] & 0xFF;
                }
                if (inputOffset >= input.length) {
                    throw new IOException("Truncated LZF back-reference");
                }
                reference -= input[inputOffset++] & 0xFF;
                length += 2;
                if (reference < 0 || length > output.length - outputOffset) {
                    throw new IOException("Invalid LZF back-reference");
                }
                while (length-- > 0) {
                    output[outputOffset++] = output[reference++];
                }
            }
        }
        if (outputOffset != output.length) {
            throw new IOException("LZF output length does not match RDB metadata");
        }
        return output;
    }

    private static void writeString(DataOutputStream output, String value) throws IOException {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        writeLength(output, bytes.length);
        output.write(bytes);
    }

    private static void writeLength(DataOutputStream output, long length) throws IOException {
        if (length < 0 || length > 0xFFFFFFFFL) {
            throw new IOException("RDB length is out of range: " + length);
        }
        if (length < 64) {
            output.writeByte((int) length);
        } else if (length < 16384) {
            output.writeByte((int) ((length >>> 8) | 0x40));
            output.writeByte((int) length);
        } else {
            output.writeByte(0x80);
            output.writeInt((int) length);
        }
    }

    private static void writeLongLittleEndian(DataOutputStream output, long value) throws IOException {
        for (int i = 0; i < Long.BYTES; i++) {
            output.writeByte((int) (value >>> (i * 8)));
        }
    }

    private static long readLongLittleEndian(DataInputStream input) throws IOException {
        long value = 0;
        for (int i = 0; i < Long.BYTES; i++) {
            value |= (long) input.readUnsignedByte() << (i * 8);
        }
        return value;
    }

    private static long readLongLittleEndian(byte[] input, int offset) throws IOException {
        if (input.length - offset < Long.BYTES) {
            throw new EOFException("RDB checksum is truncated");
        }
        long value = 0;
        for (int i = 0; i < Long.BYTES; i++) {
            value |= (long) (input[offset + i] & 0xFF) << (i * 8);
        }
        return value;
    }

    private static long readUnsignedIntLittleEndian(DataInputStream input) throws IOException {
        return Integer.toUnsignedLong(readIntLittleEndian(input));
    }

    private static int readIntLittleEndian(DataInputStream input) throws IOException {
        return input.readUnsignedByte()
                | (input.readUnsignedByte() << 8)
                | (input.readUnsignedByte() << 16)
                | (input.readUnsignedByte() << 24);
    }

    private static short readShortLittleEndian(DataInputStream input) throws IOException {
        return (short) (input.readUnsignedByte() | (input.readUnsignedByte() << 8));
    }

    private static long crc64(byte[] bytes) {
        return crc64(bytes, 0, bytes.length);
    }

    private static long crc64(byte[] bytes, int offset, int length) {
        long crc = 0;
        for (int i = offset; i < offset + length; i++) {
            crc = CRC64_TABLE[((int) crc ^ bytes[i]) & 0xFF] ^ (crc >>> 8);
        }
        return crc;
    }

    private static long[] createCrc64Table() {
        long[] table = new long[256];
        for (int i = 0; i < table.length; i++) {
            long value = i;
            for (int bit = 0; bit < Byte.SIZE; bit++) {
                value = (value & 1) == 1
                        ? (value >>> 1) ^ CRC64_POLYNOMIAL
                        : value >>> 1;
            }
            table[i] = value;
        }
        return table;
    }

    private record Length(long value, boolean encoded) {}

    private record RdbEntry(String key, Long expiryMillis, int type, Object value) {}
}
