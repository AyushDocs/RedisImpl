package repository;

import ds.Entry;
import ds.Pair;
import ds.SortedSet;
import ds.Stream;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryStorage<K, V extends Comparable<? super V>> implements Storage<K, V> {

    private final StringStorageImpl<K, V> stringStorage = new StringStorageImpl<>();
    private final ListStorageImpl<K, V> listStorage = new ListStorageImpl<>();
    private final HashStorageImpl<K, V> hashStorage = new HashStorageImpl<>();
    private final StreamStorageImpl<K, V> streamStorage = new StreamStorageImpl<>();
    private final SortedSetStorageImpl<K, V> sortedSetStorage = new SortedSetStorageImpl<>();

    private final Map<K, Long> expiryMap = new ConcurrentHashMap<>();

    public final Map<K, Stream<K, V>> streamsMap = streamStorage.streamsMap;
    public final Map<K, SortedSet<V>> sortedSetsMap = sortedSetStorage.sortedSetsMap;

    /* ---------- Expiry helpers ---------- */

    private boolean isExpired(K key, long now) {
        Long at = expiryMap.get(key);
        if (at != null && at <= now) {
            return true;
        }
        Pair<V, Long> pair = stringStorage.getValuesMap().get(key);
        return pair != null && pair.getValue() != null
                && pair.getValue() != Long.MAX_VALUE && pair.getValue() <= now;
    }

    private boolean purgeIfExpired(K key) {
        if (key != null && isExpired(key, System.currentTimeMillis())) {
            deleteInternal(key);
            return true;
        }
        return false;
    }

    private boolean deleteInternal(K key) {
        boolean removed = stringStorage.getValuesMap().remove(key) != null;
        removed |= listStorage.getListsMap().remove(key) != null;
        removed |= hashStorage.getHashesMap().remove(key) != null;
        removed |= streamStorage.streamsMap.remove(key) != null;
        removed |= sortedSetsMap.remove(key) != null;
        removed |= expiryMap.remove(key) != null;
        return removed;
    }

    private boolean existsInternal(K key) {
        return stringStorage.getValuesMap().containsKey(key)
                || listStorage.getListsMap().containsKey(key)
                || hashStorage.getHashesMap().containsKey(key)
                || streamStorage.streamsMap.containsKey(key)
                || sortedSetsMap.containsKey(key);
    }

    @Override
    public boolean exists(K key) {
        purgeIfExpired(key);
        return existsInternal(key);
    }

    @Override
    public List<K> keys() {
        purgeExpiredKeys();
        Set<K> all = new LinkedHashSet<>();
        all.addAll(stringStorage.getValuesMap().keySet());
        all.addAll(listStorage.getListsMap().keySet());
        all.addAll(hashStorage.getHashesMap().keySet());
        all.addAll(streamStorage.streamsMap.keySet());
        all.addAll(sortedSetsMap.keySet());
        return new ArrayList<>(all);
    }

    @Override
    public ValueType typeOf(K key) {
        purgeIfExpired(key);
        if (stringStorage.getValuesMap().containsKey(key)) return ValueType.STRING;
        if (listStorage.getListsMap().containsKey(key)) return ValueType.LIST;
        if (hashStorage.getHashesMap().containsKey(key)) return ValueType.HASH;
        if (sortedSetsMap.containsKey(key)) return ValueType.ZSET;
        if (streamStorage.streamsMap.containsKey(key)) return ValueType.STREAM;
        return ValueType.NONE;
    }

    @Override
    public boolean expire(K key, long delayMillis) {
        purgeIfExpired(key);
        if (!existsInternal(key)) {
            return false;
        }
        if (delayMillis <= 0) {
            deleteInternal(key);
            return true;
        }
        long at = System.currentTimeMillis() + delayMillis;
        expiryMap.put(key, at);
        Pair<V, Long> pair = stringStorage.getValuesMap().get(key);
        if (pair != null) {
            stringStorage.getValuesMap().put(key, new Pair<>(pair.getKey(), at));
        }
        return true;
    }

    @Override
    public boolean persist(K key) {
        purgeIfExpired(key);
        if (!existsInternal(key)) {
            return false;
        }
        boolean hadExpiry = expiryMap.remove(key) != null;
        Pair<V, Long> pair = stringStorage.getValuesMap().get(key);
        if (pair != null && pair.getValue() != null && pair.getValue() != Long.MAX_VALUE) {
            hadExpiry = true;
            stringStorage.getValuesMap().put(key, new Pair<>(pair.getKey(), Long.MAX_VALUE));
        }
        return hadExpiry;
    }

    @Override
    public Long expiryAtMillis(K key) {
        purgeIfExpired(key);
        Pair<V, Long> pair = stringStorage.getValuesMap().get(key);
        if (pair != null && pair.getValue() != null && pair.getValue() != Long.MAX_VALUE) {
            return pair.getValue();
        }
        return expiryMap.get(key);
    }

    @Override
    public int purgeExpiredKeys() {
        long now = System.currentTimeMillis();
        Set<K> expired = new LinkedHashSet<>();
        expiryMap.forEach((key, at) -> {
            if (at <= now) expired.add(key);
        });
        stringStorage.getValuesMap().forEach((key, pair) -> {
            if (pair.getValue() != null && pair.getValue() != Long.MAX_VALUE && pair.getValue() <= now) {
                expired.add(key);
            }
        });
        int removed = 0;
        for (K key : expired) {
            if (deleteInternal(key)) removed++;
        }
        return removed;
    }

    @Override
    public void flushAll() {
        stringStorage.getValuesMap().clear();
        listStorage.getListsMap().clear();
        hashStorage.getHashesMap().clear();
        streamStorage.streamsMap.clear();
        sortedSetsMap.clear();
        expiryMap.clear();
    }

    /* ---------- String operations ---------- */

    @Override
    public void set(K key, V value, Long timeToExpireInMillis) {
        stringStorage.set(key, value, timeToExpireInMillis);
        if (timeToExpireInMillis == null) {
            expiryMap.remove(key);
        } else {
            expiryMap.put(key, System.currentTimeMillis() + timeToExpireInMillis);
        }
    }

    @Override
    public Optional<V> get(K key) {
        purgeIfExpired(key);
        return stringStorage.get(key);
    }

    /* ---------- List operations ---------- */

    @Override
    public Integer rPush(K listKey, List<V> elements) {
        purgeIfExpired(listKey);
        return listStorage.rPush(listKey, elements);
    }

    @Override
    public Integer lPush(K listKey, List<V> elements) {
        purgeIfExpired(listKey);
        return listStorage.lPush(listKey, elements);
    }

    @Override
    public List<V> lPop(K listKey, int count) {
        purgeIfExpired(listKey);
        return listStorage.lPop(listKey, count);
    }

    @Override
    public List<V> rPop(K listKey, int count) {
        purgeIfExpired(listKey);
        return listStorage.rPop(listKey, count);
    }

    @Override
    public List<V> lRange(K listKey, int startIdx, int endIdx) {
        purgeIfExpired(listKey);
        return listStorage.lRange(listKey, startIdx, endIdx);
    }

    @Override
    public Integer lLen(K listKey) {
        purgeIfExpired(listKey);
        return listStorage.lLen(listKey);
    }

    /* ---------- Hash operations ---------- */

    @Override
    public Integer hSet(K hashKey, List<Pair<K, V>> fieldsAndValues) {
        purgeIfExpired(hashKey);
        return hashStorage.hSet(hashKey, fieldsAndValues);
    }

    @Override
    public Integer hSetNX(K hashKey, K field, V value) {
        purgeIfExpired(hashKey);
        return hashStorage.hSetNX(hashKey, field, value);
    }

    @Override
    public Optional<V> hGet(K hashKey, K field) {
        purgeIfExpired(hashKey);
        return hashStorage.hGet(hashKey, field);
    }

    @Override
    public List<V> hMGet(K hashKey, List<K> fields) {
        purgeIfExpired(hashKey);
        return hashStorage.hMGet(hashKey, fields);
    }

    @Override
    public List<Pair<K, V>> hGetAll(K hashKey) {
        purgeIfExpired(hashKey);
        return hashStorage.hGetAll(hashKey);
    }

    @Override
    public Integer hDel(K hashKey, List<K> fields) {
        purgeIfExpired(hashKey);
        return hashStorage.hDel(hashKey, fields);
    }

    @Override
    public List<K> hKeys(K hashKey) {
        purgeIfExpired(hashKey);
        return hashStorage.hKeys(hashKey);
    }

    @Override
    public List<V> hVals(K hashKey) {
        purgeIfExpired(hashKey);
        return hashStorage.hVals(hashKey);
    }

    @Override
    public Integer hLen(K hashKey) {
        purgeIfExpired(hashKey);
        return hashStorage.hLen(hashKey);
    }

    /* ---------- Stream operations ---------- */

    @Override
    public String xAdd(K streamKey, String entryId, List<Pair<K, V>> keysAndValues) {
        purgeIfExpired(streamKey);
        return streamStorage.xAdd(streamKey, entryId, keysAndValues);
    }

    @Override
    public List<Entry<K, V>> xRange(K streamKey, String startEntryId, String endEntryId) {
        purgeIfExpired(streamKey);
        return streamStorage.xRange(streamKey, startEntryId, endEntryId);
    }

    @Override
    public Map<K, List<Entry<K, V>>> xRead(List<Pair<K, String>> streamKeysAndEntryIds) {
        streamKeysAndEntryIds.forEach(pair -> purgeIfExpired(pair.getKey()));
        return streamStorage.xRead(streamKeysAndEntryIds);
    }

    @Override
    public Optional<Stream<K, V>> getStream(K key) {
        purgeIfExpired(key);
        return streamStorage.getStream(key);
    }

    /* ---------- Sorted set operations ---------- */

    @Override
    public boolean zAdd(K zSetKey, V member, double score) {
        purgeIfExpired(zSetKey);
        return sortedSetStorage.zAdd(zSetKey, member, score);
    }

    @Override
    public boolean zRem(K zSetKey, V member) {
        purgeIfExpired(zSetKey);
        return sortedSetStorage.zRem(zSetKey, member);
    }

    @Override
    public Integer zRank(K zSetKey, V member) {
        purgeIfExpired(zSetKey);
        return sortedSetStorage.zRank(zSetKey, member);
    }

    @Override
    public Integer zCard(K zSetKey) {
        purgeIfExpired(zSetKey);
        return sortedSetStorage.zCard(zSetKey);
    }

    @Override
    public Double zScore(K zSetKey, V member) {
        purgeIfExpired(zSetKey);
        return sortedSetStorage.zScore(zSetKey, member);
    }

    @Override
    public List<V> zRange(K zSetKey, int startIdx, int endIdx) {
        purgeIfExpired(zSetKey);
        return sortedSetStorage.zRange(zSetKey, startIdx, endIdx);
    }

    /* ---------- Delete ---------- */

    @Override
    public Integer delete(List<K> keys) {
        int deletedKeys = 0;
        for (K key : keys) {
            purgeIfExpired(key);
            if (deleteInternal(key)) {
                deletedKeys++;
            }
        }
        return deletedKeys;
    }

    @Override
    public StorageSnapshot<K, V> saveSnapshot() {
        purgeExpiredKeys();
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
                sortedSets,
                expiryMap);
    }

    @Override
    public void restoreSnapshot(StorageSnapshot<K, V> snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        purgeExpiredKeys();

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

        expiryMap.clear();
        snapshot.stringValues().forEach((key, pair) -> {
            if (pair.getValue() != null && pair.getValue() != Long.MAX_VALUE) {
                expiryMap.put(key, pair.getValue());
            }
        });
        snapshot.expiries().forEach((key, expiry) -> {
            if (expiry != null && expiry != Long.MAX_VALUE) {
                expiryMap.put(key, expiry);
            }
        });
    }

    private static <K, V> void replaceContents(Map<K, V> target, Map<K, V> source) {
        target.clear();
        target.putAll(source);
    }

    private static String toPaddedEntryId(Entry<?, ?> entry) {
        return String.format("%016d%016d", entry.getMillis(), entry.getSequenceNumber());
    }
}
