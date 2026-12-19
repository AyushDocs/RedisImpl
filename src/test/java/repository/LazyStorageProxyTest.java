package repository;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LazyStorageProxyTest {

    @Test
    void createsStorageOnFirstOperationAndReusesIt() {
        AtomicInteger creationCount = new AtomicInteger();
        LazyStorageProxy<String, String> proxy = new LazyStorageProxy<String, String>(() -> {
            creationCount.incrementAndGet();
            return new InMemoryStorage<String, String>();
        });

        assertEquals(0, creationCount.get());
        assertEquals(0, proxy.lLen("missing"));
        proxy.set("key", "value", null);

        assertEquals(1, creationCount.get());
        assertEquals("value", proxy.get("key").orElseThrow());
    }
}
