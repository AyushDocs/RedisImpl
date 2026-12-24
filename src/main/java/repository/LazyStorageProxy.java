package repository;

import ds.Entry;
import ds.Pair;
import ds.Stream;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

public final class LazyStorageProxy<K, V extends Comparable<? super V>> implements Storage<K, V> {

    private final Supplier<? extends Storage<K, V>> storageFactory;
    private volatile Storage<K, V> delegate;

    public LazyStorageProxy(Supplier<? extends Storage<K, V>> storageFactory) {
        this.storageFactory = Objects.requireNonNull(storageFactory, "storageFactory");
    }

    private Storage<K, V> delegate() {
        Storage<K, V> current = delegate;
        if (current == null) {
            synchronized (this) {
                current = delegate;
                if (current == null) {
                    current = Objects.requireNonNull(storageFactory.get(), "storageFactory result");
                    delegate = current;
                }
            }
        }
        return current;
    }

    @Override
    public void set(K key, V value, Long timeToExpireInMillis) {
        delegate().set(key, value, timeToExpireInMillis);
    }

    @Override
    public Optional<V> get(K key) {
        return delegate().get(key);
    }

    @Override
    public Integer delete(List<K> keys) {
        return delegate().delete(keys);
    }

    @Override
    public Integer rPush(K listKey, List<V> elements) {
        return delegate().rPush(listKey, elements);
    }

    @Override
    public Integer lPush(K listKey, List<V> elements) {
        return delegate().lPush(listKey, elements);
    }

    @Override
    public List<V> lPop(K listKey, int count) {
        return delegate().lPop(listKey, count);
    }

    @Override
    public List<V> rPop(K listKey, int count) {
        return delegate().rPop(listKey, count);
    }

    @Override
    public List<V> lRange(K listKey, int startIdx, int endIdx) {
        return delegate().lRange(listKey, startIdx, endIdx);
    }

    @Override
    public Integer lLen(K listKey) {
        return delegate().lLen(listKey);
    }

    @Override
    public Integer hSet(K hashKey, List<Pair<K, V>> fieldsAndValues) {
        return delegate().hSet(hashKey, fieldsAndValues);
    }

    @Override
    public Integer hSetNX(K hashKey, K field, V value) {
        return delegate().hSetNX(hashKey, field, value);
    }

    @Override
    public Optional<V> hGet(K hashKey, K field) {
        return delegate().hGet(hashKey, field);
    }

    @Override
    public List<V> hMGet(K hashKey, List<K> fields) {
        return delegate().hMGet(hashKey, fields);
    }

    @Override
    public List<Pair<K, V>> hGetAll(K hashKey) {
        return delegate().hGetAll(hashKey);
    }

    @Override
    public Integer hDel(K hashKey, List<K> fields) {
        return delegate().hDel(hashKey, fields);
    }

    @Override
    public List<K> hKeys(K hashKey) {
        return delegate().hKeys(hashKey);
    }

    @Override
    public List<V> hVals(K hashKey) {
        return delegate().hVals(hashKey);
    }

    @Override
    public Integer hLen(K hashKey) {
        return delegate().hLen(hashKey);
    }

    @Override
    public String xAdd(K streamKey, String entryId, List<Pair<K, V>> keysAndValues) {
        return delegate().xAdd(streamKey, entryId, keysAndValues);
    }

    @Override
    public List<Entry<K, V>> xRange(K streamKey, String startEntryId, String endEntryId) {
        return delegate().xRange(streamKey, startEntryId, endEntryId);
    }

    @Override
    public Map<K, List<Entry<K, V>>> xRead(List<Pair<K, String>> streamKeysAndEntryIds) {
        return delegate().xRead(streamKeysAndEntryIds);
    }

    @Override
    public Optional<Stream<K, V>> getStream(K key) {
        return delegate().getStream(key);
    }

    @Override
    public boolean zAdd(K zSetKey, V member, double score) {
        return delegate().zAdd(zSetKey, member, score);
    }

    @Override
    public boolean zRem(K zSetKey, V member) {
        return delegate().zRem(zSetKey, member);
    }

    @Override
    public Integer zRank(K zSetKey, V member) {
        return delegate().zRank(zSetKey, member);
    }

    @Override
    public Integer zCard(K zSetKey) {
        return delegate().zCard(zSetKey);
    }

    @Override
    public Double zScore(K zSetKey, V member) {
        return delegate().zScore(zSetKey, member);
    }

    @Override
    public List<V> zRange(K zSetKey, int startIdx, int endIdx) {
        return delegate().zRange(zSetKey, startIdx, endIdx);
    }

    @Override
    public StorageSnapshot<K, V> saveSnapshot() {
        return delegate().saveSnapshot();
    }

    @Override
    public void restoreSnapshot(StorageSnapshot<K, V> snapshot) {
        delegate().restoreSnapshot(snapshot);
    }

    @Override
    public boolean exists(K key) {
        return delegate().exists(key);
    }

    @Override
    public List<K> keys() {
        return delegate().keys();
    }

    @Override
    public ValueType typeOf(K key) {
        return delegate().typeOf(key);
    }

    @Override
    public boolean expire(K key, long delayMillis) {
        return delegate().expire(key, delayMillis);
    }

    @Override
    public boolean persist(K key) {
        return delegate().persist(key);
    }

    @Override
    public Long expiryAtMillis(K key) {
        return delegate().expiryAtMillis(key);
    }

    @Override
    public int purgeExpiredKeys() {
        return delegate().purgeExpiredKeys();
    }

    @Override
    public void flushAll() {
        delegate().flushAll();
    }
}
