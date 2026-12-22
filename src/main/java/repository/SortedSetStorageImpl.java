package repository;

import ds.SortedSet;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class SortedSetStorageImpl<K, V extends Comparable<? super V>> implements SortedSetStorage<K, V> {

    public final Map<K, SortedSet<V>> sortedSetsMap = new ConcurrentHashMap<>();

    @Override
    public boolean zAdd(K zSetKey, V member, double score) {
        sortedSetsMap.computeIfAbsent(zSetKey, k -> new SortedSet<>());
        SortedSet<V> set = sortedSetsMap.get(zSetKey);

        return set.zAdd(member, score);
    }

    @Override
    public boolean zRem(K zSetKey, V member) {
        if (!sortedSetsMap.containsKey(zSetKey)) {
            return false;
        }

        return sortedSetsMap.get(zSetKey).zRem(member);
    }

    @Override
    public Integer zRank(K zSetKey, V member) {
        if (!sortedSetsMap.containsKey(zSetKey)) {
            return 0;
        }

        return sortedSetsMap.get(zSetKey).zRank(member);
    }

    @Override
    public Integer zCard(K zSetKey) {
        if (!sortedSetsMap.containsKey(zSetKey)) {
            return 0;
        }

        return sortedSetsMap.get(zSetKey).zCard();
    }

    @Override
    public Double zScore(K zSetKey, V member) {
        if (!sortedSetsMap.containsKey(zSetKey)) {
            return null;
        }

        return sortedSetsMap.get(zSetKey).zScore(member);
    }

    @Override
    public List<V> zRange(K zSetKey, int startIdx, int endIdx) {
        if (!sortedSetsMap.containsKey(zSetKey)) {
            return Collections.emptyList();
        }

        return sortedSetsMap.get(zSetKey).zRange(startIdx, endIdx);
    }
}
