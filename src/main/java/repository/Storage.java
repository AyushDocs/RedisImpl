package repository;

import ds.Entry;
import ds.Pair;
import ds.Stream;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface Storage<K, V>
        extends StringStorage<K, V>,
                ListStorage<K, V>,
                HashStorage<K, V>,
                StreamAndSortedSetStorage<K, V> {

    StorageSnapshot<K, V> saveSnapshot();

    void restoreSnapshot(StorageSnapshot<K, V> snapshot);

    /* ---------- Key / expiry operations ---------- */

    boolean exists(K key);

    List<K> keys();

    /** @return "string", "list", "hash", "zset", "stream" or "none" */
    String typeOf(K key);

    /** Sets a relative expiry; a non-positive delay deletes the key (Redis semantics). */
    boolean expire(K key, long delayMillis);

    boolean persist(K key);

    /** @return absolute expiry epoch-millis, or null if the key has no expiry / does not exist */
    Long expiryAtMillis(K key);

    /** Removes every expired key; @return number of keys removed */
    int purgeExpiredKeys();

    void flushAll();
}
