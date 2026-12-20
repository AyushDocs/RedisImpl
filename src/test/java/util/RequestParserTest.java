package util;

import conf.Configuration;
import conf.ConfigurationConstants;
import conf.MasterConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.TestInstance;
import requests.Request;
import requests.AuthRequest;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static requests.model.Command.ECHO;
import static requests.model.Command.PING;
import static org.junit.jupiter.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RequestParserTest {
    private static Configuration conf;

    @BeforeAll
    void init() {
        conf = new MasterConfiguration();
        conf.setRole(ConfigurationConstants.ROLE.MASTER);
    }


    @Test
    void testSingleRequest() throws IOException {
        String input = "*1\r\n$4\r\nPING\r\n";
        List<Request> requests = RequestParser.parseRequests(requestBuffer(input), conf);

        assertNotNull(requests);
        assertEquals(1, requests.size());
        assertEquals(PING, requests.get(0).getCommand());
    }

    @Test
    void testMultipleRequests() throws IOException {
        String input = "*1\r\n$4\r\nPING\r\n*2\r\n$4\r\nECHO\r\n$3\r\nhey\r\n";
        List<Request> requests = RequestParser.parseRequests(requestBuffer(input), conf);

        assertNotNull(requests);
        assertEquals(2, requests.size());
        assertEquals(PING, requests.get(0).getCommand());
        assertEquals(ECHO, requests.get(1).getCommand());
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

    private ByteBuffer requestBuffer(String input) {
        byte[] bytes = input.getBytes(StandardCharsets.UTF_8);
        ByteBuffer buffer = ByteBuffer.allocate(bytes.length);
        buffer.put(bytes);
        return buffer;
    }
}