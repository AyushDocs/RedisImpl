package repository;

import ds.Pair;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import service.RdbPersistenceHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RdbCodecTest {

    @Test
    void parsesListpackEncodingsUsedByRealRedis() throws IOException {
        java.io.ByteArrayOutputStream blob = new java.io.ByteArrayOutputStream();
        blob.write(new byte[6]); // total-length + count header, filled in below
        // 6-bit string "name"
        appendEntry(blob, new byte[]{(byte) 0x84, 'n', 'a', 'm', 'e'});
        // 7-bit unsigned integer 24
        appendEntry(blob, new byte[]{24});
        // 13-bit signed integer -5: 0xDFFB -> ((0x1F)<<8)|0xFB masked to 13 bits
        appendEntry(blob, new byte[]{(byte) 0xDF, (byte) 0xFB});
        // int32 70000 (0xF3, little-endian)
        appendEntry(blob, new byte[]{(byte) 0xF3, 0x70, 0x11, 0x01, 0x00});
        blob.write(0xFF); // listpack terminator

        byte[] bytes = blob.toByteArray();
        bytes[0] = (byte) bytes.length;
        assertEquals(List.of("name", "24", "-5", "70000"), RdbCodec.parseListpack(bytes));
    }

    private static void appendEntry(java.io.ByteArrayOutputStream blob, byte[] encoded) throws IOException {
        blob.write(encoded);
        blob.write(encoded.length); // backlen (single byte suffices for these short entries)
    }

    @Test
    void decodesRedisRdbFixture() throws IOException {
        String encoded;
        try (var fixture = getClass().getClassLoader()
                .getResourceAsStream("persistence/empty_db_base64")) {
            encoded = new String(fixture.readAllBytes(), StandardCharsets.UTF_8);
        }

        StorageSnapshot<String, String> snapshot =
                RdbCodec.decode(Base64.getDecoder().decode(encoded));
        InMemoryStorage<String, String> restored = new InMemoryStorage<>();
        restored.restoreSnapshot(snapshot);

        assertTrue(restored.get("missing").isEmpty());
    }

    @Test
    void roundTripsSupportedTypesAndPersistsToDisk(@TempDir Path tempDir) throws IOException {
        InMemoryStorage<String, String> storage = new InMemoryStorage<>();
        storage.set("string", "value", null);
        storage.set("expiring", "temporary", 60_000L);
        storage.rPush("list", List.of("one", "two"));
        storage.hSet("hash", List.of(new Pair<>("field", "value")));
        storage.zAdd("sorted", "member", 1.5);

        Path rdbPath = tempDir.resolve("dump.rdb");
        RdbPersistenceHandler.save(storage, rdbPath);

        byte[] rdb = Files.readAllBytes(rdbPath);
        assertEquals("REDIS0011", new String(rdb, 0, 9, StandardCharsets.US_ASCII));
        InMemoryStorage<String, String> restored = new InMemoryStorage<>();
        assertTrue(RdbPersistenceHandler.loadIfPresent(restored, rdbPath));

        assertEquals("value", restored.get("string").orElseThrow());
        assertEquals("temporary", restored.get("expiring").orElseThrow());
        assertEquals(List.of("one", "two"), restored.lRange("list", 0, -1));
        assertEquals("value", restored.hGet("hash", "field").orElseThrow());
        assertEquals(1.5, restored.zScore("sorted", "member"), 0.0001);
        assertFalse(RdbPersistenceHandler.loadIfPresent(
                new InMemoryStorage<>(), rdbPath.resolveSibling("missing.rdb")));
    }

    @Test
    void rejectsCorruptedAndUnsupportedData() throws IOException {
        InMemoryStorage<String, String> storage = new InMemoryStorage<>();
        byte[] rdb = RdbCodec.encode(storage.saveSnapshot());
        rdb[rdb.length - 9] ^= 1;
        assertThrows(IOException.class, () -> RdbCodec.decode(rdb));
    }

    @Test
    void roundTripsStreamsAndNonStringExpiries() throws IOException {
        InMemoryStorage<String, String> storage = new InMemoryStorage<>();
        storage.rPush("list", List.of("one", "two"));
        storage.expire("list", 60_000L);
        storage.hSet("hash", List.of(new Pair<>("field", "value")));
        storage.expire("hash", 61_000L);
        storage.zAdd("sorted", "member", 1.5);
        storage.expire("sorted", 62_000L);
        storage.xAdd("stream", "1-0", List.of(new Pair<>("field", "value")));
        storage.expire("stream", 63_000L);

        InMemoryStorage<String, String> restored = new InMemoryStorage<>();
        restored.restoreSnapshot(RdbCodec.decode(RdbCodec.encode(storage.saveSnapshot())));

        assertEquals(List.of("one", "two"), restored.lRange("list", 0, -1));
        assertEquals("value", restored.hGet("hash", "field").orElseThrow());
        assertEquals(1.5, restored.zScore("sorted", "member"), 0.0001);
        assertEquals(1, restored.xRange("stream", "-", "+").size());
        assertEquals("value", restored.xRange("stream", "-", "+").get(0)
                .getKeysAndValues().get(0).getValue());
        assertTrue(restored.expiryAtMillis("list") != null);
        assertTrue(restored.expiryAtMillis("hash") != null);
        assertTrue(restored.expiryAtMillis("sorted") != null);
        assertTrue(restored.expiryAtMillis("stream") != null);
    }
}
