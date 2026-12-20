package repository;

import ds.Entry;
import ds.Pair;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class StringStorageImpl<K, V> implements StringStorage<K, V> {

    private final Map<K, Pair<V, Long>> valuesMap = new ConcurrentHashMap<>();

    @Override
    public void set(K key, V value, Long timeToExpireInMillis) {
        Long expiryTimeInMillis = timeToExpireInMillis == null ? Long.MAX_VALUE : System.currentTimeMillis() + timeToExpireInMillis;
        valuesMap.put(key, new Pair<>(value, expiryTimeInMillis));
    }

    @Override
    public Optional<V> get(K key) {
        if (valuesMap.containsKey(key)) {
            Pair<V, Long> pair = valuesMap.get(key);
            Long expiryTimeInMillis = pair.getValue();

            if (expiryTimeInMillis <= System.currentTimeMillis()) {
                valuesMap.remove(key, pair);
                return Optional.empty();
            }

            return Optional.of(pair.getKey());
        }

        return Optional.empty();
    }

    @Override
    public Integer delete(List<K> keys) {
        int count = 0;
        for (K key : keys) {
            if (valuesMap.remove(key) != null) count++;
        }
        return count;
    }

    Map<K, Pair<V, Long>> getValuesMap() {
        return valuesMap;
    }
}
