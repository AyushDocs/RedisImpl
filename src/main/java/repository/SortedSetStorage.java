package repository;

import java.util.List;

public interface SortedSetStorage<K, V> {
    boolean zAdd(K zSetKey, V member, double score);

    boolean zRem(K zSetKey, V member);

    Integer zRank(K zSetKey, V member);

    Integer zCard(K zSetKey);

    Double zScore(K zSetKey, V member);

    List<V> zRange(K zSetKey, int startIdx, int endIdx);
}
