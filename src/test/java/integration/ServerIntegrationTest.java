package integration;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import repository.InMemoryStorage;
import service.RdbPersistenceHandler;
import util.RespConstants;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ServerIntegrationTest {

    private Path dataDir;
    private int port;
    private Process master;

    private record Simple(String value) {}
    private record RespError(String value) {}

    /* ---------------- RESP client ---------------- */

    private static final class RespClient implements Closeable {
        private final Socket socket;
        private final InputStream in;
        private final BufferedOutputStream out;

        RespClient(int port) throws IOException {
            socket = new Socket("127.0.0.1", port);
            socket.setSoTimeout(5000);
            socket.setTcpNoDelay(true);
            in = new BufferedInputStream(socket.getInputStream());
            out = new BufferedOutputStream(socket.getOutputStream());
        }

        Object send(String... parts) throws IOException {
            byte[] request = encode(parts);
            writeRaw(request, 0, request.length);
            return readReply();
        }

        static byte[] encode(String... parts) {
            StringBuilder sb = new StringBuilder();
            sb.append('*').append(parts.length).append("\r\n");
            for (String part : parts) {
                byte[] bytes = part.getBytes(StandardCharsets.UTF_8);
                sb.append('$').append(bytes.length).append("\r\n").append(part).append("\r\n");
            }
            return sb.toString().getBytes(StandardCharsets.UTF_8);
        }

        void writeRaw(byte[] bytes, int offset, int length) throws IOException {
            out.write(bytes, offset, length);
            out.flush();
        }

        Object readReply() throws IOException {
            int prefix = in.read();
            if (prefix == -1) throw new IOException("server closed connection");
            String line = readLine();
            return switch (prefix) {
                case '+' -> new Simple(line);
                case '-' -> new RespError(line);
                case ':' -> Long.parseLong(line);
                case '$' -> {
                    int len = Integer.parseInt(line);
                    if (len < 0) yield null;
                    byte[] bytes = in.readNBytes(len);
                    in.readNBytes(2); // CRLF
                    yield new String(bytes, StandardCharsets.UTF_8);
                }
                case '*', '%' -> {
                    int count = Integer.parseInt(line);
                    if (count < 0) yield null;
                    int elements = prefix == '%' ? count * 2 : count; // map = key/value pairs
                    List<Object> items = new ArrayList<>(elements);
                    for (int i = 0; i < elements; i++) items.add(readReply());
                    yield items;
                }
                default -> throw new IOException("unexpected RESP prefix: " + (char) prefix);
            };
        }

        private String readLine() throws IOException {
            StringBuilder sb = new StringBuilder();
            int c;
            while ((c = in.read()) != -1) {
                if (c == '\n') break;
                if (c != '\r') sb.append((char) c);
            }
            return sb.toString();
        }

        @Override
        public void close() throws IOException {
            socket.close();
        }
    }

    /* ---------------- server process ---------------- */

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private static Process startServer(int port, Path dir, Integer replicaOfPort) throws IOException, InterruptedException {
        Files.createDirectories(dir);
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        List<String> cmd = new ArrayList<>(List.of(
                java, "-cp", System.getProperty("java.class.path"), "App", "--port", String.valueOf(port)));
        if (replicaOfPort != null) {
            cmd.add("--replicaof");
            cmd.add("127.0.0.1 " + replicaOfPort);
        }
        ProcessBuilder builder = new ProcessBuilder(cmd);
        builder.environment().put("DATA_DIR", dir.toAbsolutePath().toString());
        builder.environment().put("REDIS_PASSWORD", "");
        builder.redirectErrorStream(true);
        builder.redirectOutput(dir.resolve("server.log").toFile());
        Process process = builder.start();
        waitForPing(port, process, dir);
        return process;
    }

    private static void waitForPing(int port, Process process, Path dir) throws IOException, InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (System.nanoTime() < deadline) {
            if (!process.isAlive()) {
                String log = Files.exists(dir.resolve("server.log"))
                        ? Files.readString(dir.resolve("server.log")) : "";
                throw new AssertionError("server exited early on port " + port + ":\n" + log);
            }
            try (RespClient client = new RespClient(port)) {
                if (client.send("PING") instanceof Simple s && s.value().equals("PONG")) return;
            } catch (IOException ignored) {
                // not up yet
            }
            Thread.sleep(100);
        }
        throw new AssertionError("server did not start on port " + port);
    }

    private static void stop(Process process) throws InterruptedException {
        if (process == null) return;
        process.destroy(); // SIGTERM -> MasterServer shutdown hook saves RDB
        if (!process.waitFor(10, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            process.waitFor(5, TimeUnit.SECONDS);
        }
    }

    @BeforeAll
    void startMaster() throws Exception {
        dataDir = Files.createTempDirectory("redis-it-master");
        port = freePort();
        master = startServer(port, dataDir, null);
    }

    @AfterAll
    void stopMaster() throws Exception {
        stop(master);
    }

    private RespClient client() throws IOException {
        return new RespClient(port);
    }

    /* ---------------- tests ---------------- */

    @Test
    @Order(1)
    void connectionStubsAndPing() throws Exception {
        try (RespClient c = client()) {
            assertEquals(new Simple("PONG"), c.send("PING"));
            assertEquals("hello", c.send("PING", "hello"));
            assertEquals(new Simple("OK"), c.send("CLIENT", "SETINFO", "lib-name", "redis-cli"));
            Object hello = c.send("HELLO");
            assertTrue(hello instanceof List<?> list && list.size() == 14, String.valueOf(hello));
            Object hello3 = c.send("HELLO", "3");
            assertTrue(hello3 instanceof List<?> list && list.size() == 14, String.valueOf(hello3));
            assertEquals(new Simple("OK"), c.send("SELECT", "0"));
            assertTrue(c.send("SELECT", "1") instanceof RespError);
        }
    }

    @Test
    @Order(2)
    void stringAndKeyCommandsWithExpiry() throws Exception {
        try (RespClient c = client()) {
            assertEquals(new Simple("OK"), c.send("SET", "it:k", "v1"));
            assertEquals("v1", c.send("GET", "it:k"));
            assertEquals(new Simple("OK"), c.send("MSET", "it:m1", "a", "it:m2", "b"));
            assertEquals(java.util.Arrays.asList("a", null, "b"), c.send("MGET", "it:m1", "it:missing", "it:m2"));
            assertEquals(4L, c.send("APPEND", "it:k", "xy"));
            assertEquals("v1xy", c.send("GET", "it:k"));
            assertEquals(4L, c.send("STRLEN", "it:k"));
            assertEquals(5L, c.send("INCRBY", "it:n", "5"));
            assertEquals(3L, c.send("DECRBY", "it:n", "2"));
            assertEquals(new Simple("OK"), c.send("SET", "it:not-int", "abc"));
            Object notIntError = c.send("INCR", "it:not-int");
            assertInstanceOf(RespError.class, notIntError);
            assertEquals("ERR value is not an integer or out of range",
                    ((RespError) notIntError).value());
            assertEquals(1L, c.send("INCR", "it:incr-missing"));
            assertEquals(-1L, c.send("TTL", "it:incr-missing"));
            assertEquals(new Simple("OK"), c.send("SET", "it:incr-ttl", "5", "PX", "60000"));
            long pttlBeforeIncr = (Long) c.send("PTTL", "it:incr-ttl");
            assertEquals(6L, c.send("INCR", "it:incr-ttl"));
            long pttlAfterIncr = (Long) c.send("PTTL", "it:incr-ttl");
            assertTrue(pttlAfterIncr > 0 && pttlAfterIncr <= pttlBeforeIncr,
                    "INCR should preserve TTL, before=" + pttlBeforeIncr + " after=" + pttlAfterIncr);
            assertEquals(1L, c.send("EXISTS", "it:k", "it:missing"));
            c.send("SET", "it:other", "z");
            Object keys = c.send("KEYS", "it:*");
            assertTrue(keys instanceof List<?> list && list.contains("it:k"), String.valueOf(keys));

            // SET options
            assertEquals(new Simple("OK"), c.send("SET", "it:opt", "a", "PX", "60000"));
            long pttl = (Long) c.send("PTTL", "it:opt");
            assertTrue(pttl > 0 && pttl <= 60000, "pttl=" + pttl);
            assertNull(c.send("SET", "it:opt", "b", "NX"));
            assertEquals("a", c.send("SET", "it:opt", "b", "XX", "GET"));
            assertEquals("b", c.send("GET", "it:opt"));

            assertEquals(3L, c.send("RPUSH", "it:rpop", "a", "b", "c"));
            assertEquals("c", c.send("RPOP", "it:rpop"));
            assertEquals(List.of("b", "a"), c.send("RPOP", "it:rpop", "2"));
            assertEquals(new Simple("none"), c.send("TYPE", "it:rpop"));

            // expiry lifecycle on a string and on a list
            assertEquals(1L, c.send("PEXPIRE", "it:k", "60000"));
            assertEquals(1L, c.send("PERSIST", "it:k"));
            assertEquals(0L, c.send("PERSIST", "it:k"));
            assertEquals(1L, c.send("LPUSH", "it:list", "x"));
            assertEquals(1L, c.send("PEXPIRE", "it:list", "80"));
            Thread.sleep(200);
            assertEquals(0L, c.send("LLEN", "it:list"));
            assertEquals(new Simple("none"), c.send("TYPE", "it:list"));
            assertEquals(-2L, c.send("TTL", "it:list"));
        }
    }

    @Test
    @Order(3)
    void transactionsAndPubSub() throws Exception {
        try (RespClient c = client()) {
            assertEquals(new Simple("OK"), c.send("MULTI"));
            assertEquals(new Simple("QUEUED"), c.send("SET", "it:tx", "1"));
            assertEquals(new Simple("QUEUED"), c.send("INCR", "it:tx2"));
            Object exec = c.send("EXEC");
            assertTrue(exec instanceof List<?> list && list.size() == 2, String.valueOf(exec));
            assertEquals("1", c.send("GET", "it:tx"));
        }

        try (RespClient sub = client(); RespClient pub = client()) {
            Object subscribed = sub.send("SUBSCRIBE", "it:chan");
            assertTrue(subscribed instanceof List<?>, String.valueOf(subscribed));
            assertEquals(1L, pub.send("PUBLISH", "it:chan", "hello"));
            Object message = sub.readReply();
            assertTrue(message instanceof List<?> list && list.contains("hello"), String.valueOf(message));
        }
    }

    @Test
    @Order(4)
    void flushAllEmptiesDatabase() throws Exception {
        try (RespClient c = client()) {
            assertEquals(new Simple("OK"), c.send("FLUSHALL"));
            assertEquals(0L, c.send("EXISTS", "it:k"));
            assertEquals(List.of(), c.send("KEYS", "*"));
        }
    }

    @Test
    @Order(5)
    void restartRestoresFromPersistence() throws Exception {
        try (RespClient c = client()) {
            c.send("FLUSHALL");
            assertEquals(new Simple("OK"), c.send("SET", "it:persist", "survives"));
            assertEquals(2L, c.send("LPUSH", "it:persist-list", "a", "b"));
        }
        Thread.sleep(1500); // AOF everysec flush window
        stop(master);
        assertTrue(Files.exists(dataDir.resolve("dump.rdb")),
                "SIGTERM shutdown hook should have written dump.rdb");

        master = startServer(port, dataDir, null);
        try (RespClient c = client()) {
            assertEquals("survives", c.send("GET", "it:persist"));
            assertEquals(2L, c.send("LLEN", "it:persist-list"));
        }
    }

    @Test
    @Order(6)
    void aofIsPreferredOverNewerRdbAndFlushesOnShutdown() throws Exception {
        Path dir = Files.createTempDirectory("redis-it-aof-precedence");
        int testPort = freePort();
        Process process = startServer(testPort, dir, null);
        try (RespClient c = new RespClient(testPort)) {
            assertEquals(new Simple("OK"), c.send("SET", "it:aof", "flushed"));
            // Round-trip PING so SET's postExecute has completed before SIGTERM.
            assertEquals(new Simple("PONG"), c.send("PING"));
        } finally {
            stop(process);
        }

        Path aofPath = dir.resolve("aof.txt");
        assertEquals("*3\r\n$3\r\nSET\r\n$6\r\nit:aof\r\n$7\r\nflushed\r\n",
                Files.readString(aofPath),
                "AOF should contain raw RESP-framed commands, flushed on shutdown");

        InMemoryStorage<String, String> snapshot = new InMemoryStorage<>();
        snapshot.set("it:aof", "from-rdb", null);
        Path rdbPath = dir.resolve("dump.rdb");
        RdbPersistenceHandler.save(snapshot, rdbPath);
        Files.write(aofPath, RespClient.encode("SET", "it:aof", "from-aof"));
        Files.setLastModifiedTime(rdbPath, FileTime.fromMillis(System.currentTimeMillis() + 5000));

        Process restarted = startServer(testPort, dir, null);
        try (RespClient c = new RespClient(testPort)) {
            assertEquals("from-aof", c.send("GET", "it:aof"));
        } finally {
            stop(restarted);
        }
    }

    @Test
    @Order(7)
    void replicationPropagatesWrites() throws Exception {
        Path masterDir = Files.createTempDirectory("redis-it-repl-master");
        Path replicaDir = Files.createTempDirectory("redis-it-repl-replica");
        int masterPort = freePort();
        int replicaPort = freePort();
        Process replMaster = startServer(masterPort, masterDir, null);
        Process replReplica = startServer(replicaPort, replicaDir, masterPort);
        try {
            try (RespClient m = new RespClient(masterPort)) {
                assertEquals(new Simple("OK"), m.send("SET", "repl:k", "v"));
                assertEquals(5L, m.send("INCRBY", "repl:n", "5"));
            }
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            Object value = null;
            Object counter = null;
            while (System.nanoTime() < deadline) {
                try (RespClient r = new RespClient(replicaPort)) {
                    value = r.send("GET", "repl:k");
                    counter = r.send("GET", "repl:n");
                }
                if ("v".equals(value) && "5".equals(counter)) break;
                Thread.sleep(100);
            }
            assertEquals("v", value);
            assertEquals("5", counter);
        } finally {
            stop(replReplica);
            stop(replMaster);
        }
    }

    @Test
    @Order(8)
    void fragmentedRequestIsBufferedAcrossWrites() throws Exception {
        String value = "x".repeat(5000); // larger than the initial 4 KB buffer
        byte[] request = RespClient.encode("SET", "it:fragmented", value);
        int split = request.length / 2;
        try (RespClient c = client()) {
            c.writeRaw(request, 0, split);
            Thread.sleep(100); // force separate reads/events
            c.writeRaw(request, split, request.length - split);
            assertEquals(new Simple("OK"), c.readReply());
            assertEquals(value, c.send("GET", "it:fragmented"));
        }
    }

    @Test
    @Order(9)
    void pipelinedCommandsInOneWriteAllExecute() throws Exception {
        byte[] first = RespClient.encode("SET", "it:piped", "v");
        byte[] second = RespClient.encode("GET", "it:piped");
        byte[] combined = new byte[first.length + second.length];
        System.arraycopy(first, 0, combined, 0, first.length);
        System.arraycopy(second, 0, combined, first.length, second.length);
        try (RespClient c = client()) {
            c.writeRaw(combined, 0, combined.length);
            assertEquals(new Simple("OK"), c.readReply());
            assertEquals("v", c.readReply());
        }
    }

    @Test
    @Order(10)
    void oversizedAndInvalidBulkLengthsCloseTheClient() throws Exception {
        int tooLarge = RespConstants.MAX_BULK_LENGTH_BYTES + 1;
        try (RespClient c = client()) {
            byte[] header = ("*2\r\n$3\r\nSET\r\n$" + tooLarge + "\r\n")
                    .getBytes(StandardCharsets.UTF_8);
            c.writeRaw(header, 0, header.length);
            assertThrows(IOException.class, c::readReply);
        }

        try (RespClient c = client()) {
            byte[] negative = "*2\r\n$3\r\nSET\r\n$-2\r\n".getBytes(StandardCharsets.UTF_8);
            c.writeRaw(negative, 0, negative.length);
            assertThrows(IOException.class, c::readReply);
        }

        try (RespClient c = client()) {
            assertEquals(new Simple("PONG"), c.send("PING"));
        }
    }

    @Test
    @Order(11)
    void byteAtATimeAndEverySplitPointRequestsWork() throws Exception {
        byte[] oneByteRequest = RespClient.encode("SET", "it:bytewise", "one-byte");
        try (RespClient c = client()) {
            for (int i = 0; i < oneByteRequest.length; i++) {
                c.writeRaw(oneByteRequest, i, 1);
                Thread.sleep(1);
            }
            assertEquals(new Simple("OK"), c.readReply());
            assertEquals("one-byte", c.send("GET", "it:bytewise"));

            byte[] request = RespClient.encode("SET", "it:every-split", "value");
            for (int split = 1; split < request.length; split++) {
                c.writeRaw(request, 0, split);
                Thread.sleep(1);
                c.writeRaw(request, split, request.length - split);
                assertEquals(new Simple("OK"), c.readReply(), "split at index " + split);
            }
            assertEquals("value", c.send("GET", "it:every-split"));
        }
    }

    @Test
    @Order(12)
    void replicationTransfersLargeRdbAcrossReads() throws Exception {
        Path masterDir = Files.createTempDirectory("redis-it-large-rdb-master");
        Path replicaDir = Files.createTempDirectory("redis-it-large-rdb-replica");
        int masterPort = freePort();
        int replicaPort = freePort();
        Process replMaster = startServer(masterPort, masterDir, null);
        Process replReplica = null;
        String largeValue = "0123456789abcdef".repeat(4096); // 64 KiB, > 4 KB frame buffer
        try {
            try (RespClient m = new RespClient(masterPort)) {
                assertEquals(new Simple("OK"), m.send("SET", "rdb:large", largeValue));
                assertEquals(new Simple("OK"), m.send("SET", "rdb:small", "ok"));
            }

            replReplica = startServer(replicaPort, replicaDir, masterPort);
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            Object large = null;
            Object small = null;
            while (System.nanoTime() < deadline) {
                try (RespClient r = new RespClient(replicaPort)) {
                    large = r.send("GET", "rdb:large");
                    small = r.send("GET", "rdb:small");
                }
                if (largeValue.equals(large) && "ok".equals(small)) break;
                Thread.sleep(100);
            }
            assertEquals(largeValue, large);
            assertEquals("ok", small);
        } finally {
            stop(replReplica);
            stop(replMaster);
        }
    }

    @Test
    @Order(13)
    void concurrentIncrDuringFullResyncDoesNotDuplicateOnReplica() throws Exception {
        Path masterDir = Files.createTempDirectory("redis-it-handover-master");
        int masterPort = freePort();
        Process replMaster = startServer(masterPort, masterDir, null);
        try {
            for (int iteration = 0; iteration < 20; iteration++) {
                int replicaPort = freePort();
                Path replicaDir = Files.createTempDirectory("redis-it-handover-replica-" + iteration);
                AtomicBoolean running = new AtomicBoolean(true);
                AtomicReference<Throwable> writerError = new AtomicReference<>();
                CountDownLatch writerStarted = new CountDownLatch(1);

                byte[] incr = RespClient.encode("INCR", "handover:counter");
                byte[] batch = new byte[incr.length * 10];
                for (int i = 0; i < 10; i++) {
                    System.arraycopy(incr, 0, batch, i * incr.length, incr.length);
                }

                Thread writer = new Thread(() -> {
                    try (RespClient m = new RespClient(masterPort)) {
                        while (running.get()) {
                            m.writeRaw(batch, 0, batch.length);
                            for (int i = 0; i < 10; i++) {
                                Object reply = m.readReply();
                                if (!(reply instanceof Long)) {
                                    throw new IOException("Unexpected INCR reply: " + reply);
                                }
                            }
                            writerStarted.countDown();
                        }
                    } catch (Throwable t) {
                        if (running.get()) writerError.set(t);
                    }
                }, "handover-writer-" + iteration);
                writer.start();

                Process replReplica = null;
                try {
                    assertTrue(writerStarted.await(5, TimeUnit.SECONDS), "writer did not start");
                    replReplica = startServer(replicaPort, replicaDir, masterPort);
                    Thread.sleep(150); // keep INCR running across handshake/stream handover

                    running.set(false);
                    writer.join(5000);
                    assertFalse(writer.isAlive(), "writer did not stop");
                    if (writerError.get() != null) {
                        throw new AssertionError("writer failed", writerError.get());
                    }

                    long masterValue = getCounter(masterPort, "handover:counter");
                    assertTrue(masterValue > 0, "expected INCR writes");
                    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
                    long replicaValue = -1;
                    while (System.nanoTime() < deadline) {
                        replicaValue = getCounter(replicaPort, "handover:counter");
                        if (replicaValue > masterValue) {
                            fail("iteration " + iteration + ": duplicate INCR on replica, master="
                                    + masterValue + " replica=" + replicaValue);
                        }
                        if (replicaValue == masterValue) break;
                        Thread.sleep(20);
                    }
                    assertEquals(masterValue, replicaValue,
                            "iteration " + iteration + ": replica did not catch up");
                } finally {
                    running.set(false);
                    stop(replReplica);
                }
            }
        } finally {
            stop(replMaster);
        }
    }

    @Test
    @Order(14)
    void aofRoundTripsValuesWithSpacesAcrossRestart() throws Exception {
        Path dir = Files.createTempDirectory("redis-it-aof-spaces");
        int testPort = freePort();
        Process process = startServer(testPort, dir, null);
        long pttlBeforeShutdown;
        try (RespClient c = new RespClient(testPort)) {
            assertEquals(1L, c.send("LPUSH", "tasks", "build redis clone"));
            assertEquals(new Simple("OK"), c.send("SET", "greeting", "hello wide world"));
            assertEquals(new Simple("OK"), c.send("SET", "expiring", "v", "PX", "60000"));
            assertEquals(new Simple("OK"), c.send("SET", "ttlkey", "v"));
            assertEquals(1L, c.send("PEXPIRE", "ttlkey", "60000"));
            assertEquals(new Simple("PONG"), c.send("PING")); // ensure postExecute ran
            pttlBeforeShutdown = (Long) c.send("PTTL", "expiring");
        } finally {
            stop(process);
        }
        // Downtime must count against the TTL: AOF replay uses the absolute
        // deadline, so PTTL after restart is ~1.5 s less, not reset to 60000.
        Thread.sleep(1500);

        String aof = Files.readString(dir.resolve("aof.txt"));
        assertTrue(aof.contains("PXAT"), "SET expiry should be AOF-logged as an absolute PXAT deadline");
        assertTrue(aof.contains("PEXPIREAT"), "PEXPIRE should be AOF-logged as an absolute PEXPIREAT deadline");

        // Legacy space-delimited AOF must still load.
        Files.writeString(dir.resolve("aof.txt"), "SET legacy kept\n", java.nio.file.StandardOpenOption.APPEND);

        Process restarted = startServer(testPort, dir, null);
        try (RespClient c = new RespClient(testPort)) {
            assertEquals(List.of("build redis clone"), c.send("LRANGE", "tasks", "0", "-1"));
            assertEquals("hello wide world", c.send("GET", "greeting"));
            assertEquals("kept", c.send("GET", "legacy"));
            assertEquals("v", c.send("GET", "expiring"));
            long pttl = (Long) c.send("PTTL", "expiring");
            assertTrue(pttl > 0 && pttl <= pttlBeforeShutdown - 1000,
                    "expiring PTTL after restart=" + pttl + " (before shutdown=" + pttlBeforeShutdown + ")");
            assertEquals("v", c.send("GET", "ttlkey"));
            long ttlPttl = (Long) c.send("PTTL", "ttlkey");
            assertTrue(ttlPttl > 0 && ttlPttl <= pttlBeforeShutdown - 1000,
                    "ttlkey PTTL after restart=" + ttlPttl + " (before shutdown=" + pttlBeforeShutdown + ")");
        } finally {
            stop(restarted);
        }
    }

    @Test
    @Order(15)
    void truncatedRespAofFailsStartup() throws Exception {
        Path dir = Files.createTempDirectory("redis-it-aof-truncated");
        byte[] full = RespClient.encode("SET", "k", "value");
        Files.write(dir.resolve("aof.txt"), java.util.Arrays.copyOf(full, full.length - 3));
        int testPort = freePort();

        AssertionError error = assertThrows(AssertionError.class,
                () -> startServer(testPort, dir, null));
        assertTrue(error.getMessage().contains("Truncated AOF command"),
                error.getMessage());
        assertTrue(error.getMessage().contains("exit"), error.getMessage());
    }

    @Test
    @Order(16)
    void expiredAbsoluteDeadlineInAofDropsKeyAtStartup() throws Exception {
        Path dir = Files.createTempDirectory("redis-it-aof-expired-pexpireat");
        byte[] aof = java.util.stream.Stream.of(
                        RespClient.encode("SET", "gone", "v"),
                        RespClient.encode("PEXPIREAT", "gone", "1000000")) // long past
                .reduce(new byte[0], (a, b) -> {
                    byte[] both = java.util.Arrays.copyOf(a, a.length + b.length);
                    System.arraycopy(b, 0, both, a.length, b.length);
                    return both;
                });
        Files.write(dir.resolve("aof.txt"), aof);
        int testPort = freePort();

        Process process = startServer(testPort, dir, null);
        try (RespClient c = new RespClient(testPort)) {
            assertNull(c.send("GET", "gone"), "key with a past PEXPIREAT deadline must not exist");
            assertEquals(0L, c.send("EXISTS", "gone"));
            assertEquals(new Simple("none"), c.send("TYPE", "gone"));
        } finally {
            stop(process);
        }
    }

    @Test
    @Order(17)
    void idleSubscriberReceivesMessageWithoutSending() throws Exception {
        // Regression guard for batched replies: the subscriber goes fully
        // idle (no reads pending, nothing sent) while a message is published.
        // The message must be written to its socket immediately, not sit in
        // a per-client output buffer waiting for its next read batch.
        try (RespClient sub = client(); RespClient pub = client()) {
            assertEquals(new Simple("OK"), pub.send("FLUSHALL"));
            Object subscribed = sub.send("SUBSCRIBE", "idle:chan");
            assertTrue(subscribed instanceof List<?>, String.valueOf(subscribed));

            Thread.sleep(500); // subscriber idle: no traffic on its socket
            assertEquals(1L, pub.send("PUBLISH", "idle:chan", "while-idle"));

            Object message = sub.readReply(); // blocks up to socket timeout
            assertEquals(List.of("message", "idle:chan", "while-idle"), message);

            Thread.sleep(300); // idle again before a second publish
            assertEquals(1L, pub.send("PUBLISH", "idle:chan", "again"));
            assertEquals(List.of("message", "idle:chan", "again"), sub.readReply());
        }
    }

    @Test
    @Order(18)
    void blpopWakesUpWhenPushArrives() throws Exception {
        try (RespClient c = client()) {
            assertEquals(new Simple("OK"), c.send("FLUSHALL"));
        }
        CountDownLatch started = new CountDownLatch(1);
        AtomicReference<Object> result = new AtomicReference<>();
        AtomicReference<Exception> failure = new AtomicReference<>();
        Thread blocked = new Thread(() -> {
            try (RespClient bc = client()) {
                started.countDown();
                result.set(bc.send("BLPOP", "it:blpop", "10"));
            } catch (Exception e) {
                failure.set(e);
            }
        }, "blpop-test-client");
        blocked.setDaemon(true);
        blocked.start();
        assertTrue(started.await(5, TimeUnit.SECONDS));
        Thread.sleep(300); // let the BLPOP register as blocked on the server

        try (RespClient c = client()) {
            assertEquals(1L, c.send("LPUSH", "it:blpop", "woken"));
        }
        blocked.join(6000);
        assertFalse(blocked.isAlive(), "BLPOP client was not woken by LPUSH");
        if (failure.get() != null) throw failure.get();
        assertEquals(List.of("it:blpop", "woken"), result.get());
    }

    private static long getCounter(int port, String key) throws IOException {
        try (RespClient c = new RespClient(port)) {
            Object value = c.send("GET", key);
            return value == null ? 0L : Long.parseLong((String) value);
        }
    }
}
