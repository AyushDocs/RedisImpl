package repository;

import ds.Entry;
import ds.Pair;
import ds.Stream;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface StreamAndSortedSetStorage<K, V> {
    String xAdd(K streamKey, String entryId, List<Pair<K, V>> keysAndValues);

    List<Entry<K, V>> xRange(K streamKey, String startEntryId, String endEntryId);

    Map<K, List<Entry<K, V>>> xRead(List<Pair<K, String>> streamKeysAndEntryIds);

    Optional<Stream<K, V>> getStream(K key);

    boolean zAdd(K zSetKey, V member, double score);

    boolean zRem(K zSetKey, V member);

    Integer zRank(K zSetKey, V member);

    Integer zCard(K zSetKey);

    Double zScore(K zSetKey, V member);

    List<V> zRange(K zSetKey, int startIdx, int endIdx);
}
