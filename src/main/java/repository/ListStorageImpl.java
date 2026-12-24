package repository;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class ListStorageImpl<K, V> implements ListStorage<K, V> {

    private final Map<K, List<V>> listsMap = new ConcurrentHashMap<>();

    @Override
    public Integer rPush(K listKey, List<V> elements) {
        listsMap.computeIfAbsent(listKey, k -> new LinkedList<>());

        List<V> list = listsMap.get(listKey);
        list.addAll(elements);
        return list.size();
    }

    @Override
    public Integer lPush(K listKey, List<V> elements) {
        listsMap.computeIfAbsent(listKey, k -> new LinkedList<>());

        List<V> list = listsMap.get(listKey);
        for (V ele : elements) {
            list.add(0, ele);
        }
        return list.size();
    }

    @Override
    public List<V> lPop(K listKey, int count) {
        List<V> list = listsMap.get(listKey);
        if (list == null || list.isEmpty()) return Collections.emptyList();

        List<V> poppedElements;
        if (count >= list.size()) {
            poppedElements = new LinkedList<>(list);
            list.clear();
            return poppedElements;
        }

        poppedElements = new LinkedList<>();
        for (int i = 0; i < count; i++) {
            poppedElements.add(list.remove(0));
        }
        if (list.isEmpty()) {
            listsMap.remove(listKey);
        }
        return poppedElements;
    }

    @Override
    public List<V> rPop(K listKey, int count) {
        List<V> list = listsMap.get(listKey);
        if (list == null || list.isEmpty()) return Collections.emptyList();

        List<V> poppedElements = new LinkedList<>();
        int toPop = Math.min(count, list.size());
        for (int i = 0; i < toPop; i++) {
            poppedElements.add(list.remove(list.size() - 1));
        }
        if (list.isEmpty()) {
            listsMap.remove(listKey);
        }
        return poppedElements;
    }

    @Override
    public List<V> lRange(K listKey, int startIdx, int endIdx) {
        List<V> list = listsMap.get(listKey);
        if (list == null || list.isEmpty()) return Collections.emptyList();

        int size = list.size();
        if (startIdx < 0) {
            startIdx = Math.max(0, startIdx + size);
        }
        if (endIdx < 0) {
            endIdx = Math.max(0, endIdx + size);
        }

        if (startIdx > endIdx || startIdx >= size) return Collections.emptyList();

        endIdx = Math.min(endIdx, size - 1);
        return list.subList(startIdx, endIdx + 1);
    }

    @Override
    public Integer lLen(K listKey) {
        return listsMap.containsKey(listKey) ? listsMap.get(listKey).size() : 0;
    }

    Integer delete(List<K> keys) {
        int count = 0;
        for (K key : keys) {
            if (listsMap.remove(key) != null) count++;
        }
        return count;
    }

    Map<K, List<V>> getListsMap() {
        return listsMap;
    }
}
