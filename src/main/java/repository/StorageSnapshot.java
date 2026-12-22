package repository;

import ds.Pair;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * An immutable memento of an {@link InMemoryStorage} state.
 */
public final class StorageSnapshot<K, V> {
    private final Map<K, Pair<V, Long>> stringValues;
    private final Map<K, List<V>> lists;
    private final Map<K, Map<K, V>> hashes;
    private final Map<K, List<StreamEntry<K, V>>> streams;
    private final Map<K, Map<V, Double>> sortedSets;
    private final Map<K, Long> expiries;

    StorageSnapshot(
            Map<K, Pair<V, Long>> stringValues,
            Map<K, List<V>> lists,
            Map<K, Map<K, V>> hashes,
            Map<K, List<StreamEntry<K, V>>> streams,
            Map<K, Map<V, Double>> sortedSets,
            Map<K, Long> expiries) {
        this.stringValues = Collections.unmodifiableMap(new HashMap<>(stringValues));
        this.lists = copyLists(lists);
        this.hashes = copyMaps(hashes);
        this.streams = copyStreams(streams);
        this.sortedSets = copyMaps(sortedSets);
        Map<K, Long> copyExpiries = new HashMap<>(expiries);
        copyExpiries.values().removeIf(value -> value == null);
        this.expiries = Collections.unmodifiableMap(copyExpiries);
    }

    Map<K, Pair<V, Long>> stringValues() {
        return stringValues;
    }

    Map<K, List<V>> lists() {
        return lists;
    }

    Map<K, Map<K, V>> hashes() {
        return hashes;
    }

    Map<K, List<StreamEntry<K, V>>> streams() {
        return streams;
    }

    Map<K, Map<V, Double>> sortedSets() {
        return sortedSets;
    }

    Map<K, Long> expiries() {
        return expiries;
    }

    private static <K, V> Map<K, List<V>> copyLists(Map<K, List<V>> source) {
        Map<K, List<V>> copy = new HashMap<>();
        source.forEach((key, values) ->
                copy.put(key, Collections.unmodifiableList(new ArrayList<>(values))));
        return Collections.unmodifiableMap(copy);
    }

    private static <K, A, B> Map<K, Map<A, B>> copyMaps(Map<K, Map<A, B>> source) {
        Map<K, Map<A, B>> copy = new HashMap<>();
        source.forEach((key, values) ->
                copy.put(key, Collections.unmodifiableMap(new LinkedHashMap<>(values))));
        return Collections.unmodifiableMap(copy);
    }

    private static <K, V> Map<K, List<StreamEntry<K, V>>> copyStreams(
            Map<K, List<StreamEntry<K, V>>> source) {
        Map<K, List<StreamEntry<K, V>>> copy = new HashMap<>();
        source.forEach((key, entries) ->
                copy.put(key, Collections.unmodifiableList(new ArrayList<>(entries))));
        return Collections.unmodifiableMap(copy);
    }

    record StreamEntry<K, V>(String entryId, List<Pair<K, V>> values) {
        StreamEntry {
            values = Collections.unmodifiableList(new ArrayList<>(values));
        }
    }
}
