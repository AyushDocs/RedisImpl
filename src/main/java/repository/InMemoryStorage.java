package repository;

import ds.Entry;
import ds.Pair;
import ds.SortedSet;
import ds.Stream;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class InMemoryStorage<K, V extends Comparable<? super V>> implements Storage<K, V> {

    private final StringStorageImpl<K, V> stringStorage = new StringStorageImpl<>();
    private final ListStorageImpl<K, V> listStorage = new ListStorageImpl<>();
    private final HashStorageImpl<K, V> hashStorage = new HashStorageImpl<>();
    private final StreamStorageImpl<K, V> streamStorage = new StreamStorageImpl<>();
    private final SortedSetStorageImpl<K, V> sortedSetStorage = new SortedSetStorageImpl<>();

    public final Map<K, Stream<K, V>> streamsMap = streamStorage.streamsMap;
    public final Map<K, SortedSet<V>> sortedSetsMap = sortedSetStorage.sortedSetsMap;

    /* ---------- String operations ---------- */

    @Override
    public void set(K key, V value, Long timeToExpireInMillis) {
        stringStorage.set(key, value, timeToExpireInMillis);
    }

    @Override
    public Optional<V> get(K key) {
        return stringStorage.get(key);
    }

    /* ---------- List operations ---------- */

    @Override
    public Integer rPush(K listKey, List<V> elements) {
        return listStorage.rPush(listKey, elements);
    }

    @Override
    public Integer lPush(K listKey, List<V> elements) {
        return listStorage.lPush(listKey, elements);
    }

    @Override
    public List<V> lPop(K listKey, int count) {
        return listStorage.lPop(listKey, count);
    }

    @Override
    public List<V> lRange(K listKey, int startIdx, int endIdx) {
        return listStorage.lRange(listKey, startIdx, endIdx);
    }

    @Override
    public Integer lLen(K listKey) {
        return listStorage.lLen(listKey);
    }

    /* ---------- Hash operations ---------- */

    @Override
    public Integer hSet(K hashKey, List<Pair<K, V>> fieldsAndValues) {
        return hashStorage.hSet(hashKey, fieldsAndValues);
    }

    @Override
    public Integer hSetNX(K hashKey, K field, V value) {
        return hashStorage.hSetNX(hashKey, field, value);
    }

    @Override
    public Optional<V> hGet(K hashKey, K field) {
        return hashStorage.hGet(hashKey, field);
    }

    @Override
    public List<V> hMGet(K hashKey, List<K> fields) {
        return hashStorage.hMGet(hashKey, fields);
    }

    @Override
    public List<Pair<K, V>> hGetAll(K hashKey) {
        return hashStorage.hGetAll(hashKey);
    }

    @Override
    public Integer hDel(K hashKey, List<K> fields) {
        return hashStorage.hDel(hashKey, fields);
    }

    @Override
    public List<K> hKeys(K hashKey) {
        return hashStorage.hKeys(hashKey);
    }

    @Override
    public List<V> hVals(K hashKey) {
        return hashStorage.hVals(hashKey);
    }

    @Override
    public Integer hLen(K hashKey) {
        return hashStorage.hLen(hashKey);
    }

    /* ---------- Stream operations ---------- */

    @Override
    public String xAdd(K streamKey, String entryId, List<Pair<K, V>> keysAndValues) {
        return streamStorage.xAdd(streamKey, entryId, keysAndValues);
    }

    @Override
    public List<Entry<K, V>> xRange(K streamKey, String startEntryId, String endEntryId) {
        return streamStorage.xRange(streamKey, startEntryId, endEntryId);
    }

    @Override
    public Map<K, List<Entry<K, V>>> xRead(List<Pair<K, String>> streamKeysAndEntryIds) {
        return streamStorage.xRead(streamKeysAndEntryIds);
    }

    @Override
    public Optional<Stream<K, V>> getStream(K key) {
        return streamStorage.getStream(key);
    }

    /* ---------- Sorted set operations ---------- */

    @Override
    public boolean zAdd(K zSetKey, V member, double score) {
        return sortedSetStorage.zAdd(zSetKey, member, score);
    }

    @Override
    public boolean zRem(K zSetKey, V member) {
        return sortedSetStorage.zRem(zSetKey, member);
    }

    @Override
    public Integer zRank(K zSetKey, V member) {
        return sortedSetStorage.zRank(zSetKey, member);
    }

    @Override
    public Integer zCard(K zSetKey) {
        return sortedSetStorage.zCard(zSetKey);
    }

    @Override
    public Double zScore(K zSetKey, V member) {
        return sortedSetStorage.zScore(zSetKey, member);
    }

    @Override
    public List<V> zRange(K zSetKey, int startIdx, int endIdx) {
        return sortedSetStorage.zRange(zSetKey, startIdx, endIdx);
    }

    /* ---------- Delete ---------- */

    @Override
    public Integer delete(List<K> keys) {
        int deletedKeys = 0;
        long now = System.currentTimeMillis();
        for (K key : keys) {
            Pair<V, Long> stringValue = stringStorage.getValuesMap().remove(key);
            boolean removed = stringValue != null && stringValue.getValue() > now;
            removed |= listStorage.getListsMap().remove(key) != null;
            removed |= hashStorage.getHashesMap().remove(key) != null;
            removed |= streamStorage.streamsMap.remove(key) != null;
            removed |= sortedSetsMap.remove(key) != null;
            if (removed) {
                deletedKeys++;
            }
        }
        return deletedKeys;
    }

    @Override
    public StorageSnapshot<K, V> saveSnapshot() {
        Map<K, List<StorageSnapshot.StreamEntry<K, V>>> streams = new HashMap<>();
        streamStorage.streamsMap.forEach((key, stream) -> {
            List<StorageSnapshot.StreamEntry<K, V>> entries = new ArrayList<>();
            for (Entry<K, V> entry : stream.getRange(0, stream.size() - 1)) {
                entries.add(new StorageSnapshot.StreamEntry<>(
                        toPaddedEntryId(entry),
                        new ArrayList<>(entry.getKeysAndValues())));
            }
            streams.put(key, entries);
        });

        Map<K, Map<V, Double>> sortedSets = new HashMap<>();
        sortedSetsMap.forEach((key, sortedSet) -> {
            Map<V, Double> members = new HashMap<>();
            for (V member : sortedSet.zRange(0, sortedSet.zCard() - 1)) {
                members.put(member, sortedSet.zScore(member));
            }
            sortedSets.put(key, members);
        });

        return new StorageSnapshot<>(
                new HashMap<>(stringStorage.getValuesMap()),
                listStorage.getListsMap(),
                hashStorage.getHashesMap(),
                streams,
                sortedSets);
    }

    @Override
    public void restoreSnapshot(StorageSnapshot<K, V> snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");

        Map<K, Stream<K, V>> restoredStreams = new HashMap<>();
        snapshot.streams().forEach((key, entries) -> {
            Stream<K, V> stream = new Stream<>();
            for (StorageSnapshot.StreamEntry<K, V> entry : entries) {
                stream.addEntry(entry.entryId(), new ArrayList<>(entry.values()));
            }
            restoredStreams.put(key, stream);
        });

        Map<K, SortedSet<V>> restoredSortedSets = new HashMap<>();
        snapshot.sortedSets().forEach((key, members) -> {
            SortedSet<V> sortedSet = new SortedSet<>();
            members.forEach(sortedSet::zAdd);
            restoredSortedSets.put(key, sortedSet);
        });

        Map<K, List<V>> restoredLists = new HashMap<>();
        snapshot.lists().forEach((key, values) ->
                restoredLists.put(key, new ArrayList<>(values)));

        Map<K, Map<K, V>> restoredHashes = new HashMap<>();
        snapshot.hashes().forEach((key, values) ->
                restoredHashes.put(key, new LinkedHashMap<>(values)));

        replaceContents(stringStorage.getValuesMap(), snapshot.stringValues());
        replaceContents(listStorage.getListsMap(), restoredLists);
        replaceContents(hashStorage.getHashesMap(), restoredHashes);
        replaceContents(streamStorage.streamsMap, restoredStreams);
        replaceContents(sortedSetsMap, restoredSortedSets);
    }

    private static <K, V> void replaceContents(Map<K, V> target, Map<K, V> source) {
        target.clear();
        target.putAll(source);
    }

    private static String toPaddedEntryId(Entry<?, ?> entry) {
        return String.format("%016d%016d", entry.getMillis(), entry.getSequenceNumber());
    }
}
