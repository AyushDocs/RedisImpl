package requests.master;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import repository.RepositoryManager;
import repository.Storage;
import requests.AbstractRequest;
import requests.model.Command;
import requests.model.Response;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class KeysAndStringsCommandTest {
    private final Storage<String, String> storage = RepositoryManager.getInstance();
    private final MasterRequestFactory factory = new MasterRequestFactory();

    @AfterEach
    void cleanUp() {
        storage.flushAll();
    }

    private String execute(Command command, String... items) throws Exception {
        List<String> parts = new java.util.ArrayList<>();
        parts.add(command.getName());
        parts.addAll(List.of(items));
        Response response = ((AbstractRequest) factory.create(command, parts)).doExecute();
        return response.getResponseAsStr();
    }

    @Test
    void existsAndKeys() throws Exception {
        execute(Command.of("SET"), "kt:a", "1");
        execute(Command.of("SET"), "kt:b", "2");
        assertEquals(":2\r\n", execute(Command.of("EXISTS"), "kt:a", "kt:b", "kt:missing"));
        assertEquals(":0\r\n", execute(Command.of("EXISTS"), "kt:missing"));

        String keys = execute(Command.of("KEYS"), "kt:*");
        assertTrue(keys.contains("kt:a") && keys.contains("kt:b"), keys);
        assertFalse(execute(Command.of("KEYS"), "other:*").contains("kt:"));
    }

    @Test
    void ttlExpirePersistLifecycle() throws Exception {
        execute(Command.of("SET"), "kt:ttl", "v");
        assertEquals(":-1\r\n", execute(Command.of("TTL"), "kt:ttl"));
        assertEquals(":-2\r\n", execute(Command.of("TTL"), "kt:missing"));
        assertEquals(":1\r\n", execute(Command.of("EXPIRE"), "kt:ttl", "100"));
        long ttl = Long.parseLong(execute(Command.of("TTL"), "kt:ttl").replaceAll("[^0-9-]", ""));
        assertTrue(ttl > 0 && ttl <= 100, "ttl=" + ttl);
        assertTrue(Long.parseLong(execute(Command.of("PTTL"), "kt:ttl").replaceAll("[^0-9-]", "")) > 0);
        assertEquals(":1\r\n", execute(Command.of("PERSIST"), "kt:ttl"));
        assertEquals(":-1\r\n", execute(Command.of("TTL"), "kt:ttl"));
        assertEquals(":0\r\n", execute(Command.of("PERSIST"), "kt:ttl"));
        assertEquals(":0\r\n", execute(Command.of("EXPIRE"), "kt:missing", "10"));
    }

    @Test
    void incrByDecrByAppendStrLen() throws Exception {
        assertEquals(":5\r\n", execute(Command.of("INCRBY"), "kt:n", "5"));
        assertEquals(":3\r\n", execute(Command.of("DECRBY"), "kt:n", "2"));
        assertEquals(":4\r\n", execute(Command.of("INCRBY"), "kt:n", "1"));
        assertEquals("-ERR value is not an integer or out of range\r\n",
                execute(Command.of("SET"), "kt:s", "abc").equals("+OK\r\n")
                        ? execute(Command.of("INCRBY"), "kt:s", "1") : "setup failed");

        assertEquals(":5\r\n", execute(Command.of("APPEND"), "kt:a", "hello"));
        assertEquals(":11\r\n", execute(Command.of("APPEND"), "kt:a", " world"));
        assertEquals(":11\r\n", execute(Command.of("STRLEN"), "kt:a"));
        assertEquals(":0\r\n", execute(Command.of("STRLEN"), "kt:missing"));

        execute(Command.of("RPUSH"), "kt:list", "x");
        assertTrue(execute(Command.of("APPEND"), "kt:list", "y").startsWith("-WRONGTYPE"));
        assertTrue(execute(Command.of("INCRBY"), "kt:list", "1").startsWith("-WRONGTYPE"));
    }

    @Test
    void msetMget() throws Exception {
        assertEquals("+OK\r\n", execute(Command.of("MSET"), "kt:m1", "v1", "kt:m2", "v2"));
        String mget = execute(Command.of("MGET"), "kt:m1", "kt:missing", "kt:m2");
        assertTrue(mget.startsWith("*3\r\n") && mget.contains("v1") && mget.contains("v2"), mget);
        assertTrue(mget.contains("$-1\r\n"), mget);
    }

    @Test
    void setOptionsPxNxXxGet() throws Exception {
        assertEquals("+OK\r\n", execute(Command.of("SET"), "kt:o", "a", "PX", "60000"));
        assertTrue(Long.parseLong(execute(Command.of("PTTL"), "kt:o").replaceAll("[^0-9-]", "")) > 0);
        assertEquals("$-1\r\n", execute(Command.of("SET"), "kt:o", "b", "NX"));
        assertEquals("a", storage.get("kt:o").orElse(null));
        String old = execute(Command.of("SET"), "kt:o", "b", "XX", "GET");
        assertTrue(old.contains("a"), old);
        assertEquals("b", storage.get("kt:o").orElse(null));
        assertEquals("$-1\r\n", execute(Command.of("SET"), "kt:absent", "x", "XX"));
        assertEquals("+OK\r\n", execute(Command.of("SET"), "kt:absent", "x", "EX", "100"));
    }

    @Test
    void expireWorksOnListsHashesAndZSets() throws Exception {
        execute(Command.of("RPUSH"), "kt:list", "x");
        execute(Command.of("HSET"), "kt:hash", "f", "v");
        execute(Command.of("ZADD"), "kt:zset", "2", "m");
        assertEquals(":1\r\n", execute(Command.of("PEXPIRE"), "kt:list", "60000"));
        assertEquals(":1\r\n", execute(Command.of("EXPIRE"), "kt:hash", "60"));
        assertEquals(":1\r\n", execute(Command.of("PEXPIRE"), "kt:zset", "60000"));
        assertTrue(Long.parseLong(execute(Command.of("PTTL"), "kt:list").replaceAll("[^0-9-]", "")) > 0);
        assertEquals("+list\r\n", execute(Command.of("TYPE"), "kt:list"));
        assertEquals("+hash\r\n", execute(Command.of("TYPE"), "kt:hash"));
        assertEquals("+zset\r\n", execute(Command.of("TYPE"), "kt:zset"));
        assertEquals("+none\r\n", execute(Command.of("TYPE"), "kt:missing"));
    }
}
