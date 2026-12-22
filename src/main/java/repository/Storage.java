package repository;


import java.util.List;

public interface Storage<K, V>
        extends StringStorage<K, V>,
                ListStorage<K, V>,
                HashStorage<K, V>,
                StreamStorage<K, V>,
                SortedSetStorage<K, V> {

    StorageSnapshot<K, V> saveSnapshot();

    void restoreSnapshot(StorageSnapshot<K, V> snapshot);

    /* ---------- Key / expiry operations ---------- */

    boolean exists(K key);

    List<K> keys();

    ValueType typeOf(K key);

    boolean expire(K key, long delayMillis);

    boolean persist(K key);

    Long expiryAtMillis(K key);

    int purgeExpiredKeys();

    void flushAll();
}
