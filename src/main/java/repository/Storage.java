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
}
