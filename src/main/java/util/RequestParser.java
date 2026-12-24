package util;

import conf.Configuration;
import lombok.NoArgsConstructor;
import repository.RdbCodec;
import repository.RepositoryManager;
import requests.RequestFactory;
import requests.Request;
import requests.model.Command;

import java.io.IOException;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static util.RespConstants.ASTERISK;

@NoArgsConstructor(access = lombok.AccessLevel.PRIVATE)
public class RequestParser {

    /**
     * Parses one complete client request from a read-mode buffer.
     * Throws BufferUnderflowException when the request is incomplete.
     */
    public static Request parseRequest(ByteBuffer buffer, Configuration conf) throws IOException {
        List<String> items = parseItems(buffer);
        Command command = Command.getCommandByName(items.get(0).toUpperCase(Locale.ROOT));
        return RequestFactory.createRequest(conf, command, items);
    }

    /**
     * Parses one complete subscriber-mode request from a read-mode buffer.
     * Throws BufferUnderflowException when the request is incomplete.
     */
    public static Request parseSubscriberRequest(ByteBuffer buffer) throws IOException {
        List<String> items = parseItems(buffer);
        Command command = Command.getCommandByName(items.get(0).toUpperCase(Locale.ROOT));
        return RequestFactory.createSubscriberRequest(command, items);
    }

    /**
     * Parses one complete replication request from a read-mode buffer.
     * Throws BufferUnderflowException when the request is incomplete.
     */
    public static Request parseReplicationRequest(ByteBuffer buffer) throws IOException {
        // The replication stream can contain non-array simple replies (for example
        // +OK written back by the master for a replica ACK); skip them as before.
        char c;
        do {
            c = (char) buffer.get();
        } while (c != ASTERISK);

        List<String> items = readItems(buffer);
        Command command = Command.getCommandByName(items.get(0).toUpperCase(Locale.ROOT));
        try {
            return RequestFactory.createReplicationRequest(command, items);
        } catch (IllegalArgumentException e) {
            throw new IOException(e.getMessage());
        }
    }

    public static List<Request> parseRequests(ByteBuffer buffer, Configuration conf) throws IOException {
        List<Request> requests = new ArrayList<>();
        buffer.flip();
        try {
            while (buffer.hasRemaining()) {
                int commandStart = buffer.position();
                try {
                    requests.add(parseRequest(buffer, conf));
                } catch (BufferUnderflowException e) {
                    buffer.position(commandStart);
                    break;
                }
            }
        } finally {
            buffer.compact();
        }
        return requests;
    }

    public static List<Request> parseSubscriberRequests(ByteBuffer buffer) throws IOException {
        List<Request> requests = new ArrayList<>();
        buffer.flip();
        try {
            while (buffer.hasRemaining()) {
                int commandStart = buffer.position();
                try {
                    requests.add(parseSubscriberRequest(buffer));
                } catch (BufferUnderflowException e) {
                    buffer.position(commandStart);
                    break;
                }
            }
        } finally {
            buffer.compact();
        }
        return requests;
    }

    public static List<Request> parseReplicationRequests(ByteBuffer buffer) throws IOException {
        List<Request> requests = new ArrayList<>();
        buffer.flip();
        try {
            while (buffer.hasRemaining()) {
                int commandStart = buffer.position();
                try {
                    requests.add(parseReplicationRequest(buffer));
                } catch (BufferUnderflowException e) {
                    buffer.position(commandStart);
                    break;
                }
            }
        } finally {
            buffer.compact();
        }
        return requests;
    }

    public static void parseRdbFile(ByteBuffer buffer) throws IOException {
        byte[] rdb = new byte[buffer.remaining()];
        buffer.get(rdb);
        RepositoryManager.getInstance().restoreSnapshot(RdbCodec.decode(rdb));
    }

    public static requests.Request parseAOFRequests(String line) {
        List<String> parts = List.of(line.split(" "));
        return RequestFactory.createAOFRequest(parts.toArray(new String[0]));
    }

    /**
     * Parses one RESP-framed AOF command from a read-mode buffer positioned at
     * '*'. Throws BufferUnderflowException for a truncated final command.
     */
    public static requests.Request parseAOFRequest(ByteBuffer buffer) throws IOException {
        List<String> items = parseItems(buffer);
        return RequestFactory.createAOFRequest(items.toArray(new String[0]));
    }

    private static List<String> parseItems(ByteBuffer buffer) throws IOException {
        char c = (char) buffer.get();
        if (c != ASTERISK) {
            throw new IOException("Invalid byte, expected array " + c);
        }
        return readItems(buffer);
    }

    private static List<String> readItems(ByteBuffer buffer) throws IOException {
        List<Object> rawItems = RespDeserializer.parseArray(buffer);
        if (rawItems == null) {
            throw new IOException("Invalid null command array");
        }
        List<String> items = rawItems.stream().map(i -> (String) i).toList();
        if (items.isEmpty() || items.get(0) == null) {
            throw new IOException("Invalid empty command");
        }
        return items;
    }
}
