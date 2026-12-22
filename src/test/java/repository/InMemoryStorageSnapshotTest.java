package repository;

import ds.Pair;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class InMemoryStorageSnapshotTest {

    @Test
    void restoresAllStorageTypesToSavedState() {
        InMemoryStorage<String, String> storage = new InMemoryStorage<>();
        storage.set("string", "before", null);
        storage.rPush("list", List.of("before"));
        storage.hSet("hash", List.of(new Pair<>("field", "before")));
        storage.xAdd("stream", "1-0", List.of(new Pair<>("field", "before")));
        storage.zAdd("sorted", "member-before", 1.0);
        StorageSnapshot<String, String> snapshot = storage.saveSnapshot();

        storage.set("string", "after", null);
        storage.rPush("list", List.of("after"));
        storage.hSet("hash", List.of(new Pair<>("field", "after")));
        storage.xAdd("stream", "2-0", List.of(new Pair<>("field", "after")));
        storage.zAdd("sorted", "member-after", 2.0);
        storage.restoreSnapshot(snapshot);

        assertEquals("before", storage.get("string").orElseThrow());
        assertEquals(List.of("before"), storage.lRange("list", 0, -1));
        assertEquals("before", storage.hGet("hash", "field").orElseThrow());
        assertEquals(1, storage.xRange("stream", "-", "+").size());
        assertEquals(List.of("member-before"), storage.zRange("sorted", 0, 0));
        assertNull(storage.zScore("sorted", "member-after"));

        storage.rPush("list", List.of("after-restore"));
        storage.hSet("hash", List.of(new Pair<>("field", "after-restore")));
        storage.restoreSnapshot(snapshot);

        assertEquals(List.of("before"), storage.lRange("list", 0, -1));
        assertEquals("before", storage.hGet("hash", "field").orElseThrow());
    }

    @Test
    void restoresExpiriesAcrossEveryStorageType() {
        InMemoryStorage<String, String> storage = new InMemoryStorage<>();
        storage.rPush("list", List.of("value"));
        storage.hSet("hash", List.of(new Pair<>("field", "value")));
        storage.xAdd("stream", "1-0", List.of(new Pair<>("field", "value")));
        storage.zAdd("sorted", "member", 1.0);

        storage.expire("list", 60_000L);
        storage.expire("hash", 61_000L);
        storage.expire("stream", 62_000L);
        storage.expire("sorted", 63_000L);

        StorageSnapshot<String, String> snapshot = storage.saveSnapshot();
        InMemoryStorage<String, String> restored = new InMemoryStorage<>();
        restored.restoreSnapshot(snapshot);

        assertEquals(storage.expiryAtMillis("list"), restored.expiryAtMillis("list"));
        assertEquals(storage.expiryAtMillis("hash"), restored.expiryAtMillis("hash"));
        assertEquals(storage.expiryAtMillis("stream"), restored.expiryAtMillis("stream"));
        assertEquals(storage.expiryAtMillis("sorted"), restored.expiryAtMillis("sorted"));
    }
}
