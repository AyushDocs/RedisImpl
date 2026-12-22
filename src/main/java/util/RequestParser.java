package util;

import conf.Configuration;
import lombok.NoArgsConstructor;
import repository.RdbCodec;
import repository.RepositoryManager;
import requests.RequestFactory;
import requests.Request;
import requests.model.Command;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

import static util.RespConstants.ASTERISK;

@NoArgsConstructor(access = lombok.AccessLevel.PRIVATE)
public class RequestParser {

    public static List<Request> parseRequests(ByteBuffer buffer, Configuration conf) throws IOException {
        List<Request> requests = new ArrayList<>();
        buffer.flip();

        while (buffer.hasRemaining()) {
            char c = (char) buffer.get();
            if (c != ASTERISK) {
                throw new IOException("Invalid byte, expected array " + c);
            }

            List<String> items = RespDeserializer.parseArray(buffer)
            .stream()
            .map(i -> (String) i)
            .toList();

            Command command = Command.getCommandByName(items.get(0).toUpperCase());
            requests.add(RequestFactory.createRequest(conf, command, items));
        }

        buffer.clear();
        return requests;
    }

    public static List<Request> parseSubscriberRequests(ByteBuffer buffer) throws IOException {
        List<Request> requests = new ArrayList<>();
        buffer.flip();

        while (buffer.hasRemaining()) {
            char c = (char) buffer.get();
            if (c != ASTERISK) {
                throw new IOException("Invalid byte, expected array " + c);
            }

            List<String> items = RespDeserializer.parseArray(buffer)
            .stream()
            .map(i -> (String) i)
            .toList();

            Command command = Command.getCommandByName(items.get(0).toUpperCase());
            requests.add(RequestFactory.createSubscriberRequest(command, items));
        }

        buffer.clear();
        return requests;
    }

    public static List<Request> parseReplicationRequests(ByteBuffer buffer) throws IOException {
        List<Request> requests = new ArrayList<>();
        buffer.flip();

        while (buffer.hasRemaining()) {
            char c = (char) buffer.get();
            if (c != ASTERISK) {
                continue;
            }

            List<Object> itemsTmp = RespDeserializer.parseArray(buffer);
            List<String> items = itemsTmp.stream().map(i -> (String) i).toList();

            Command command = Command.getCommandByName(items.get(0).toUpperCase());

            try {
                requests.add(RequestFactory.createReplicationRequest(command, items));
            } catch (IllegalArgumentException e) {
                throw new IOException(e.getMessage());
            }
        }

        buffer.clear();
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
}
