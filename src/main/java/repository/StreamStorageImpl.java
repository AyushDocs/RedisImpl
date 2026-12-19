package repository;

import ds.Entry;
import ds.Pair;
import ds.Stream;
import exceptions.InvalidEntryIdException;

import static conf.constants.Constants.*;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class StreamStorageImpl<K, V> implements StreamAndSortedSetStorage<K, V> {

    public final Map<K, Stream<K, V>> streamsMap = new ConcurrentHashMap<>();

    @Override
    public String xAdd(K streamKey, String entryId, List<Pair<K, V>> keysAndValues) {
        Stream<K, V> stream = streamsMap.computeIfAbsent(streamKey, k -> new Stream<>());
        entryId = autoGenerateEntryId(entryId, stream);

        String[] parts = entryId.split(HYPHEN);
        long millis = Long.parseLong(parts[0]), lastMillis = stream.getLastMillis();
        long sequenceNumber = Long.parseLong(parts[1]), lastSequenceNumber = stream.getLastSequenceNumber();

        if (ZERO_STREAM_ENTRY_ID.equals(entryId)) {
            throw new InvalidEntryIdException("Invalid entry id", entryId, stream.getLastEntryId());
        }
        if (lastMillis > millis) {
            throw new InvalidEntryIdException("Invalid millis", entryId, stream.getLastEntryId());
        }
        if (lastMillis == millis && lastSequenceNumber >= sequenceNumber) {
            throw new InvalidEntryIdException("Invalid sequence number", entryId, stream.getLastEntryId());
        }

        stream.addEntry(getPaddedEntryId(entryId), keysAndValues);
        return entryId;
    }

    @Override
    public List<Entry<K, V>> xRange(K streamKey, String startEntryId, String endEntryId) {
        Stream<K, V> stream = streamsMap.get(streamKey);

        startEntryId = processStartEntry(startEntryId);
        endEntryId = processEndEntry(endEntryId, stream);

        startEntryId = getPaddedEntryId(startEntryId);
        endEntryId = getPaddedEntryId(endEntryId);

        int startIdx = stream.findIndex(startEntryId);
        if (startIdx == -1) {
            startIdx = stream.findCeil(startEntryId);
        }

        int endIdx = stream.findIndex(endEntryId);
        if (endIdx == -1) {
            endIdx = stream.findCeil(endEntryId);
            endIdx--;
        }

        return stream.getRange(startIdx, endIdx);
    }

    @Override
    public Map<K, List<Entry<K, V>>> xRead(List<Pair<K, String>> streamKeysAndEntryIds) {
        Map<K, List<Entry<K, V>>> map = new LinkedHashMap<>();

        for (Pair<K, String> pair : streamKeysAndEntryIds) {
            K streamKey = pair.getKey();
            Stream<K, V> stream = streamsMap.get(streamKey);

            String startEntryId = pair.getValue();
            startEntryId = getPaddedEntryId(processStartEntry(startEntryId));

            int startIdx = stream.findIndex(startEntryId);
            if (startIdx == -1) {
                startIdx = stream.findCeil(startEntryId);
            } else {
                startIdx++;
            }

            List<Entry<K, V>> entries = stream.getRange(startIdx, stream.size() - 1);
            map.put(streamKey, entries);
        }

        return map;
    }

    @Override
    public Optional<Stream<K, V>> getStream(K key) {
        if (streamsMap.containsKey(key)) {
            return Optional.of(streamsMap.get(key));
        }

        return Optional.empty();
    }

    static String getPaddedEntryId(String entryId) {
        String[] parts = entryId.split(HYPHEN);

        String paddedMillis = String.format("%16s", parts[0]).replace(' ', '0');
        String paddedSequenceNumber = String.format("%16s", parts[1]).replace(' ', '0');

        return paddedMillis + paddedSequenceNumber;
    }

    static String autoGenerateEntryId(String entryId, Stream<?, ?> stream) {
        long lastMillis = stream.getLastMillis();
        long lastSequenceNumber = stream.getLastSequenceNumber();

        long millis, sequenceNumber;
        String[] parts = entryId.split(HYPHEN);

        if (parts.length == 1 && ASTERISK.equals(parts[0])) {
            millis = System.currentTimeMillis();
            sequenceNumber = millis == lastMillis ? lastSequenceNumber + 1 : 0;
        } else if (ASTERISK.equals(parts[1])) {
            millis = Long.parseLong(parts[0]);
            sequenceNumber = millis == lastMillis ? lastSequenceNumber + 1 : 0;
        } else {
            millis = Long.parseLong(parts[0]);
            sequenceNumber = Long.parseLong(parts[1]);
        }

        return millis + HYPHEN + sequenceNumber;
    }

    String processStartEntry(String entryId) {
        String[] parts = entryId.split(HYPHEN);

        if (parts.length == 0 && HYPHEN.equals(entryId)) {
            return ZERO_STREAM_ENTRY_ID;
        } else if (parts.length == 1) {
            return entryId + HYPHEN + ZERO;
        }

        return entryId;
    }

    String processEndEntry(String entryId, Stream<K, V> stream) {
        String[] parts = entryId.split(HYPHEN);

        if (parts.length == 1 && PLUS.equals(parts[0])) {
            return stream.getLastEntryId();
        } else if (parts.length == 1) {
            return entryId + HYPHEN + MAX_LONG_VALUE;
        }

        return entryId;
    }

    @Override
    public boolean zAdd(K zSetKey, V member, double score) {
        throw new UnsupportedOperationException("Use SortedSetStorageImpl for sorted set operations");
    }

    @Override
    public boolean zRem(K zSetKey, V member) {
        throw new UnsupportedOperationException("Use SortedSetStorageImpl for sorted set operations");
    }

    @Override
    public Integer zRank(K zSetKey, V member) {
        throw new UnsupportedOperationException("Use SortedSetStorageImpl for sorted set operations");
    }

    @Override
    public Integer zCard(K zSetKey) {
        throw new UnsupportedOperationException("Use SortedSetStorageImpl for sorted set operations");
    }

    @Override
    public Double zScore(K zSetKey, V member) {
        throw new UnsupportedOperationException("Use SortedSetStorageImpl for sorted set operations");
    }

    @Override
    public List<V> zRange(K zSetKey, int startIdx, int endIdx) {
        throw new UnsupportedOperationException("Use SortedSetStorageImpl for sorted set operations");
    }
}
