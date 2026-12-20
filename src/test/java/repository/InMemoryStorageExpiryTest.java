package repository;

import ds.Pair;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Expiry/type/keys behaviour on an isolated InMemoryStorage instance. */
class InMemoryStorageExpiryTest {
    private InMemoryStorage<String, String> storage;

    @BeforeEach
    void setUp() {
        storage = new InMemoryStorage<>();
    }

    @Test
    void expireAppliesToEveryType() throws InterruptedException {
        storage.set("s", "v", null);
        storage.rPush("l", List.of("a"));
        storage.hSet("h", List.of(new Pair<>("f", "v")));
        storage.zAdd("z", "m", 1.0);
        storage.xAdd("x", "*", List.of(new Pair<>("f", "v")));

        assertEquals("string", storage.typeOf("s"));
        assertEquals("list", storage.typeOf("l"));
        assertEquals("hash", storage.typeOf("h"));
        assertEquals("zset", storage.typeOf("z"));
        assertEquals("stream", storage.typeOf("x"));
        assertEquals("none", storage.typeOf("missing"));

        for (String key : List.of("s", "l", "h", "z", "x")) {
            assertTrue(storage.expire(key, 30), key);
        }
        Thread.sleep(60);

        for (String key : List.of("s", "l", "h", "z", "x")) {
            assertFalse(storage.exists(key), key);
            assertEquals("none", storage.typeOf(key), key);
        }
        assertEquals(0, storage.keys().size());
    }

    @Test
    void persistAndExpiryQueries() {
        storage.set("k", "v", null);
        assertFalse(storage.persist("k")); // no expiry to remove
        assertTrue(storage.expire("k", 60_000));
        Long at = storage.expiryAtMillis("k");
        assertNotNull(at);
        assertTrue(at > System.currentTimeMillis());
        assertTrue(storage.persist("k"));
        assertNull(storage.expiryAtMillis("k"));
        assertFalse(storage.expire("missing", 1000));
        assertFalse(storage.persist("missing"));
    }

    @Test
    void nonPositiveExpireDeletesKey() {
        storage.rPush("l", List.of("a"));
        assertTrue(storage.expire("l", 0));
        assertFalse(storage.exists("l"));
    }

    @Test
    void keysAndFlushAll() {
        storage.set("a", "1", null);
        storage.set("b", "2", null);
        storage.rPush("c", List.of("x"));
        assertEquals(3, storage.keys().size());
        storage.flushAll();
        assertTrue(storage.keys().isEmpty());
    }

    @Test
    void purgeExpiredKeysSweepsWithoutAccess() throws InterruptedException {
        storage.hSet("h", List.of(new Pair<>("f", "v")));
        storage.expire("h", 20);
        Thread.sleep(40);
        assertEquals(1, storage.purgeExpiredKeys());
        assertEquals(0, storage.purgeExpiredKeys());
    }
}
