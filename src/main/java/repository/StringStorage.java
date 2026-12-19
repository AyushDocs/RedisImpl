package repository;

import java.util.List;
import java.util.Optional;

public interface StringStorage<K, V> {
    void set(K key, V value, Long timeToExpireInMillis);

    Optional<V> get(K key);

    Integer delete(List<K> keys);
}
