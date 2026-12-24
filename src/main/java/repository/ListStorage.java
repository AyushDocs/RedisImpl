package repository;

import java.util.List;

public interface ListStorage<K, V> {
    Integer rPush(K listKey, List<V> elements);

    Integer lPush(K listKey, List<V> elements);

    List<V> lPop(K listKey, int count);

    List<V> rPop(K listKey, int count);

    List<V> lRange(K listKey, int startIdx, int endIdx);

    Integer lLen(K listKey);
}
