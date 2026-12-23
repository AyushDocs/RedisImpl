package service;

import conf.Configuration;
import conf.SlaveConfiguration;
import requests.Request;
import requests.model.Client;
import util.RequestParser;
import util.RespSerializer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import lombok.extern.slf4j.Slf4j;
import static util.RespConstants.OK_SIMPLE_STRING;
import static util.RespConstants.PONG_SIMPLE_STRING;

@Slf4j
public class SlaveReplicationHandler extends Thread {
    private static final Pattern FULL_RESYNC_PATTERN = Pattern.compile("^\\+FULLRESYNC (?<replId>\\w+) (?<offset>\\d+)\\r\\n$");

    private final Configuration conf;

    public SlaveReplicationHandler(Configuration conf) {
        this.conf = conf;
    }

    @Override
    public void run() {
        syncWithMaster();
    }

    private void syncWithMaster () {
        SlaveConfiguration slaveConfiguration = (SlaveConfiguration) conf;

        String masterHost = slaveConfiguration.getMasterHost();
        int masterPort = slaveConfiguration.getMasterPort();
        int retryDelay = 1000;

        while (true) {
            try (SocketChannel ignored = SocketChannel.open()) {
                ignored.connect(new InetSocketAddress(masterHost, masterPort));
                break;
            } catch (IOException e) {
                log.info("Port not open, retrying...", e);
                try {
                    Thread.sleep(retryDelay);
                } catch (InterruptedException ignored) {
                }
            }
        }

        try (SocketChannel socketChannel = SocketChannel.open()) {
            socketChannel.connect(new InetSocketAddress(masterHost, masterPort));
            socketChannel.configureBlocking(true);

            Client client = new Client(socketChannel);

            initiateHandshake(client);
            receiveRdbFile(client);

            log.info("Waiting for requests from master...");
            while (true) {
                ByteBuffer buffer = client.getBuffer();
                if (!client.ensureBufferCapacity()) {
                    throw new IOException("Replication request exceeds maximum frame buffer size");
                }

                int read = client.read(buffer);
                if (read == -1) {
                    break;
                }
                if (read == 0) {
                    continue;
                }

                List<Request> requests = RequestParser.parseReplicationRequests(buffer);

                for (Request request : requests) {
                    CommandExecutor.getInstance().execute(request, client);
                }
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private void initiateHandshake(Client client) throws IOException {
        String password = System.getenv("REDIS_PASSWORD");
        if (password != null && !password.isEmpty()) {
            String auth = RespSerializer.asArray(List.of("AUTH", password));
            client.write(auth.getBytes(StandardCharsets.UTF_8));
            if (!OK_SIMPLE_STRING.equals(readLine(client))) {
                throw new IOException("Handshake with master failed, expected OK for AUTH");
            }
        }

        // Max of length of (PONG, OK, FULL_RESYNC)
        // Send PING
        String PING = RespSerializer.asArray(List.of("PING"));
        client.write(PING.getBytes(StandardCharsets.UTF_8));

        String response1 = readLine(client);
        if (!PONG_SIMPLE_STRING.equals(response1)) {
            throw new IOException("Handshake with master failed, expected PONG");
        }

        // Send REPLCONF listening-port
        String REPL_CONF_1 = RespSerializer.asArray(List.of("REPLCONF", "listening-port", conf.getPort().toString()));
        client.write(REPL_CONF_1.getBytes(StandardCharsets.UTF_8));

        String response2 = readLine(client);
        if (!OK_SIMPLE_STRING.equals(response2)) {
            throw new IOException("Handshake with master failed, expected OK for REPLCONF listening-port");
        }

        // Send REPLCONF capa
        String REPL_CONF_2 = RespSerializer.asArray(List.of("REPLCONF", "capa", "psync2"));
        client.write(REPL_CONF_2.getBytes(StandardCharsets.UTF_8));

        String response3 = readLine(client);
        if (!OK_SIMPLE_STRING.equals(response3)) {
            throw new IOException("Handshake with master failed, expected OK for REPLCONF capa");
        }

        // Send PSYNC
        String PSYNC = RespSerializer.asArray(List.of("PSYNC", "?", "-1"));
        client.write(PSYNC.getBytes(StandardCharsets.UTF_8));

        String response4 = readLine(client);
        Matcher matcher = FULL_RESYNC_PATTERN.matcher(response4);
        if (!matcher.matches()) {
            throw new IOException("Handshake with master failed, expected proper response for PSYNC");
        }

        log.info("Handshake completed");
    }

    private void receiveRdbFile(Client client) throws IOException {
        String header = readLine(client);
        if (!header.startsWith("$")) {
            throw new IOException("Expected an RDB bulk-string header, got: " + header.replace("\r", "\\r").replace("\n", "\\n"));
        }

        int length;
        try {
            length = Integer.parseInt(header.substring(1, header.length() - 2));
        } catch (NumberFormatException e) {
            throw new IOException("Invalid RDB bulk-string length", e);
        }
        if (length < 0) {
            throw new IOException("Invalid negative RDB bulk-string length");
        }

        ByteBuffer rdb = ByteBuffer.allocate(length);
        while (rdb.hasRemaining()) {
            int read = client.read(rdb);
            if (read == -1) {
                throw new IOException("RDB bulk string ended before its declared length");
            }
        }
        rdb.flip();
        CommandExecutor.getInstance().lock();
        try {
            RequestParser.parseRdbFile(rdb);
        } finally {
            CommandExecutor.getInstance().unlock();
        }
    }

    private String readLine(Client client) throws IOException {
        ByteArrayOutputStream line = new ByteArrayOutputStream();
        ByteBuffer nextByte = ByteBuffer.allocate(1);
        int previous = -1;

        while (line.size() <= 4096) {
            nextByte.clear();
            int read = client.read(nextByte);
            if (read == -1) {
                throw new IOException("Connection closed while reading replication response");
            }
            int current = nextByte.array()[0] & 0xFF;
            line.write(current);
            if (previous == '\r' && current == '\n') {
                return line.toString(StandardCharsets.UTF_8);
            }
            previous = current;
        }
        throw new IOException("Replication response line exceeds maximum length");
    }
}
