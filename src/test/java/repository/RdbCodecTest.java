package repository;

import ds.Pair;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import service.RdbPersistenceHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RdbCodecTest {

    @Test
    void decodesRedisRdbFixture() throws IOException {
        String encoded;
        try (var fixture = getClass().getClassLoader()
                .getResourceAsStream("persistence/empty_db_base64")) {
            encoded = new String(fixture.readAllBytes(), StandardCharsets.UTF_8);
        }

        StorageSnapshot<String, String> snapshot =
                RdbCodec.decode(Base64.getDecoder().decode(encoded));
        InMemoryStorage<String, String> restored = new InMemoryStorage<>();
        restored.restoreSnapshot(snapshot);

        assertTrue(restored.get("missing").isEmpty());
    }

    @Test
    void roundTripsSupportedTypesAndPersistsToDisk(@TempDir Path tempDir) throws IOException {
        InMemoryStorage<String, String> storage = new InMemoryStorage<>();
        storage.set("string", "value", null);
        storage.set("expiring", "temporary", 60_000L);
        storage.rPush("list", List.of("one", "two"));
        storage.hSet("hash", List.of(new Pair<>("field", "value")));
        storage.zAdd("sorted", "member", 1.5);

        Path rdbPath = tempDir.resolve("dump.rdb");
        RdbPersistenceHandler.save(storage, rdbPath);

        byte[] rdb = Files.readAllBytes(rdbPath);
        assertEquals("REDIS0011", new String(rdb, 0, 9, StandardCharsets.US_ASCII));
        InMemoryStorage<String, String> restored = new InMemoryStorage<>();
        assertTrue(RdbPersistenceHandler.loadIfPresent(restored, rdbPath));

        assertEquals("value", restored.get("string").orElseThrow());
        assertEquals("temporary", restored.get("expiring").orElseThrow());
        assertEquals(List.of("one", "two"), restored.lRange("list", 0, -1));
        assertEquals("value", restored.hGet("hash", "field").orElseThrow());
        assertEquals(1.5, restored.zScore("sorted", "member"), 0.0001);
        assertFalse(RdbPersistenceHandler.loadIfPresent(
                new InMemoryStorage<>(), rdbPath.resolveSibling("missing.rdb")));
    }

    @Test
    void rejectsCorruptedAndUnsupportedData() throws IOException {
        InMemoryStorage<String, String> storage = new InMemoryStorage<>();
        byte[] rdb = RdbCodec.encode(storage.saveSnapshot());
        rdb[rdb.length - 9] ^= 1;
        assertThrows(IOException.class, () -> RdbCodec.decode(rdb));

        storage.xAdd("stream", "1-0", List.of(new Pair<>("field", "value")));
        assertThrows(IOException.class, () -> RdbCodec.encode(storage.saveSnapshot()));
    }
}
