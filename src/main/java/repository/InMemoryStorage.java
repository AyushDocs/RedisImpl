package repository;

import ds.Entry;
import ds.Pair;
import ds.SortedSet;
import ds.Stream;

import java.util.List;
import java.util.Map;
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

    /* ---------- Delete (spans strings and lists) ---------- */

    @Override
    public Integer delete(List<K> keys) {
        int removedFromStrings = stringStorage.delete(keys);
        int removedFromLists = listStorage.delete(keys);
        return removedFromStrings + removedFromLists;
    }
}
