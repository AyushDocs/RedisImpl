package util;

import conf.Configuration;
import conf.MasterConfiguration;
import core.Role;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.TestInstance;
import requests.Request;
import requests.AuthRequest;
import requests.model.Command;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RequestParserTest {
    private static Configuration conf;

    @BeforeAll
    void init() {
        conf = new MasterConfiguration();
        conf.setRole(Role.MASTER);
    }


    @Test
    void testSingleRequest() throws IOException {
        String input = "*1\r\n$4\r\nPING\r\n";
        List<Request> requests = RequestParser.parseRequests(requestBuffer(input), conf);

        assertNotNull(requests);
        assertEquals(1, requests.size());
        assertEquals(Command.of("PING"), requests.get(0).getCommand());
    }

    @Test
    void testMultipleRequests() throws IOException {
        String input = "*1\r\n$4\r\nPING\r\n*2\r\n$4\r\nECHO\r\n$3\r\nhey\r\n";
        List<Request> requests = RequestParser.parseRequests(requestBuffer(input), conf);

        assertNotNull(requests);
        assertEquals(2, requests.size());
        assertEquals(Command.of("PING"), requests.get(0).getCommand());
        assertEquals(Command.of("ECHO"), requests.get(1).getCommand());
    }

    @Test
    void testEmptyInput() throws IOException {
        List<Request> requests = RequestParser.parseRequests(requestBuffer(""), conf);
        assertTrue(requests.isEmpty());
    }

    @Test
    void testInvalidInput() {
        String invalidInput = "*1\r\n$3\r\nHAHAHA"; // Invalid bulk string

        assertThrows(IOException.class,
                () -> RequestParser.parseRequests(requestBuffer(invalidInput), conf));
    }

    @Test
    void parsesAuthRequest() throws IOException {
        List<Request> requests = RequestParser.parseRequests(
                requestBuffer("*2\r\n$4\r\nAUTH\r\n$6\r\nsecret\r\n"), conf);

        assertEquals(1, requests.size());
        assertInstanceOf(AuthRequest.class, requests.get(0));
    }

    @Test
    void everyPrefixOfACommandIsIncompleteNotInvalid() throws IOException {
        byte[] full = "*3\r\n$3\r\nSET\r\n$3\r\nkey\r\n$5\r\nvalue\r\n"
                .getBytes(StandardCharsets.UTF_8);

        for (int split = 1; split < full.length; split++) {
            ByteBuffer buffer = ByteBuffer.allocate(full.length);
            buffer.put(full, 0, split);

            List<Request> partial = RequestParser.parseRequests(buffer, conf);
            assertTrue(partial.isEmpty(), "split at index " + split);
            assertEquals(split, buffer.position(),
                    "partial bytes should be preserved at split " + split);

            buffer.put(full, split, full.length - split);
            List<Request> complete = RequestParser.parseRequests(buffer, conf);
            assertEquals(1, complete.size(), "split at index " + split);
            assertEquals(Command.of("SET"), complete.get(0).getCommand());
        }
    }

    private ByteBuffer requestBuffer(String input) {
        byte[] bytes = input.getBytes(StandardCharsets.UTF_8);
        ByteBuffer buffer = ByteBuffer.allocate(bytes.length);
        buffer.put(bytes);
        return buffer;
    }
}