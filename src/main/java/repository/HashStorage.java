package repository;

import ds.Pair;

import java.util.List;
import java.util.Optional;

public interface HashStorage<K, V> {
    Integer hSet(K hashKey, List<Pair<K, V>> fieldsAndValues);

    Integer hSetNX(K hashKey, K field, V value);

    Optional<V> hGet(K hashKey, K field);

    List<V> hMGet(K hashKey, List<K> fields);

    List<Pair<K, V>> hGetAll(K hashKey);

    Integer hDel(K hashKey, List<K> fields);

    List<K> hKeys(K hashKey);

    List<V> hVals(K hashKey);

    Integer hLen(K hashKey);
}
