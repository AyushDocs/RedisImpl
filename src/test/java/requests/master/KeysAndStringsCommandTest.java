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

/** New key/string commands, exercised through the request factories. */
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
        execute(Command.SET, "kt:a", "1");
        execute(Command.SET, "kt:b", "2");
        assertEquals(":2\r\n", execute(Command.EXISTS, "kt:a", "kt:b", "kt:missing"));
        assertEquals(":0\r\n", execute(Command.EXISTS, "kt:missing"));

        String keys = execute(Command.KEYS, "kt:*");
        assertTrue(keys.contains("kt:a") && keys.contains("kt:b"), keys);
        assertFalse(execute(Command.KEYS, "other:*").contains("kt:"));
    }

    @Test
    void ttlExpirePersistLifecycle() throws Exception {
        execute(Command.SET, "kt:ttl", "v");
        assertEquals(":-1\r\n", execute(Command.TTL, "kt:ttl"));
        assertEquals(":-2\r\n", execute(Command.TTL, "kt:missing"));
        assertEquals(":1\r\n", execute(Command.EXPIRE, "kt:ttl", "100"));
        long ttl = Long.parseLong(execute(Command.TTL, "kt:ttl").replaceAll("[^0-9-]", ""));
        assertTrue(ttl > 0 && ttl <= 100, "ttl=" + ttl);
        assertTrue(Long.parseLong(execute(Command.PTTL, "kt:ttl").replaceAll("[^0-9-]", "")) > 0);
        assertEquals(":1\r\n", execute(Command.PERSIST, "kt:ttl"));
        assertEquals(":-1\r\n", execute(Command.TTL, "kt:ttl"));
        assertEquals(":0\r\n", execute(Command.PERSIST, "kt:ttl"));
        assertEquals(":0\r\n", execute(Command.EXPIRE, "kt:missing", "10"));
    }

    @Test
    void incrByDecrByAppendStrLen() throws Exception {
        assertEquals(":5\r\n", execute(Command.INCRBY, "kt:n", "5"));
        assertEquals(":3\r\n", execute(Command.DECRBY, "kt:n", "2"));
        assertEquals(":4\r\n", execute(Command.INCRBY, "kt:n", "1"));
        assertEquals("-ERR value is not an integer or out of range\r\n",
                execute(Command.SET, "kt:s", "abc").equals("+OK\r\n")
                        ? execute(Command.INCRBY, "kt:s", "1") : "setup failed");

        assertEquals(":5\r\n", execute(Command.APPEND, "kt:a", "hello"));
        assertEquals(":11\r\n", execute(Command.APPEND, "kt:a", " world"));
        assertEquals(":11\r\n", execute(Command.STRLEN, "kt:a"));
        assertEquals(":0\r\n", execute(Command.STRLEN, "kt:missing"));

        execute(Command.RPUSH, "kt:list", "x");
        assertTrue(execute(Command.APPEND, "kt:list", "y").startsWith("-WRONGTYPE"));
        assertTrue(execute(Command.INCRBY, "kt:list", "1").startsWith("-WRONGTYPE"));
    }

    @Test
    void msetMget() throws Exception {
        assertEquals("+OK\r\n", execute(Command.MSET, "kt:m1", "v1", "kt:m2", "v2"));
        String mget = execute(Command.MGET, "kt:m1", "kt:missing", "kt:m2");
        assertTrue(mget.startsWith("*3\r\n") && mget.contains("v1") && mget.contains("v2"), mget);
        assertTrue(mget.contains("$-1\r\n"), mget);
    }

    @Test
    void setOptionsPxNxXxGet() throws Exception {
        assertEquals("+OK\r\n", execute(Command.SET, "kt:o", "a", "PX", "60000"));
        assertTrue(Long.parseLong(execute(Command.PTTL, "kt:o").replaceAll("[^0-9-]", "")) > 0);
        assertEquals("$-1\r\n", execute(Command.SET, "kt:o", "b", "NX"));
        assertEquals("a", storage.get("kt:o").orElse(null));
        String old = execute(Command.SET, "kt:o", "b", "XX", "GET");
        assertTrue(old.contains("a"), old);
        assertEquals("b", storage.get("kt:o").orElse(null));
        assertEquals("$-1\r\n", execute(Command.SET, "kt:absent", "x", "XX"));
        assertEquals("+OK\r\n", execute(Command.SET, "kt:absent", "x", "EX", "100"));
    }

    @Test
    void expireWorksOnListsHashesAndZSets() throws Exception {
        execute(Command.RPUSH, "kt:list", "x");
        execute(Command.HSET, "kt:hash", "f", "v");
        execute(Command.ZADD, "kt:zset", "2", "m");
        assertEquals(":1\r\n", execute(Command.PEXPIRE, "kt:list", "60000"));
        assertEquals(":1\r\n", execute(Command.EXPIRE, "kt:hash", "60"));
        assertEquals(":1\r\n", execute(Command.PEXPIRE, "kt:zset", "60000"));
        assertTrue(Long.parseLong(execute(Command.PTTL, "kt:list").replaceAll("[^0-9-]", "")) > 0);
        assertEquals("+list\r\n", execute(Command.TYPE, "kt:list"));
        assertEquals("+hash\r\n", execute(Command.TYPE, "kt:hash"));
        assertEquals("+zset\r\n", execute(Command.TYPE, "kt:zset"));
        assertEquals("+none\r\n", execute(Command.TYPE, "kt:missing"));
    }
}
