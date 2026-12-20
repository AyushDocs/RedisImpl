package requests.chain;

import org.junit.jupiter.api.Test;
import requests.AuthRequest;
import requests.LoggingRequestDecorator;
import requests.MetricsRequestDecorator;
import requests.PingRequest;
import requests.model.Client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class RequestPolicyTest {

    @Test
    void requiresCorrectPasswordBeforeExecutingCommands() throws IOException {
        AtomicLong ticker = new AtomicLong();
        RateLimitHandler limiter = new RateLimitHandler(10, 1_000, ticker::get);
        AuthHandler auth = new AuthHandler("secret", limiter);
        auth.setNext(limiter).setNext(new ExecutionHandler());
        RecordingClient client = new RecordingClient();

        auth.handle(new PingRequest(), client);
        assertEquals("-NOAUTH Authentication required.\r\n", client.output());

        client.clear();
        auth.handle(new AuthRequest("wrong"), client);
        assertEquals("-WRONGPASS invalid username-password pair\r\n", client.output());
        assertFalse(client.isAuthenticated());

        client.clear();
        auth.handle(new AuthRequest("secret"), client);
        assertEquals("+OK\r\n", client.output());
        assertTrue(client.isAuthenticated());

        client.clear();
        auth.handle(new PingRequest(), client);
        assertEquals("+PONG\r\n", client.output());
    }

    @Test
    void successfulAuthConsumesOnlyOneRequestFromTheRateLimit() throws IOException {
        RateLimitHandler limiter = new RateLimitHandler(1, 1_000, () -> 0);
        AuthHandler auth = new AuthHandler("secret", limiter);
        auth.setNext(limiter).setNext(new ExecutionHandler());
        RecordingClient client = new RecordingClient();

        auth.handle(new AuthRequest("secret"), client);

        assertTrue(client.isAuthenticated());
        assertEquals("+OK\r\n", client.output());
    }

    @Test
    void authenticatesDecoratedAuthRequests() throws IOException {
        RateLimitHandler limiter = new RateLimitHandler(10, 1_000, () -> 0);
        AuthHandler auth = new AuthHandler("secret", limiter);
        auth.setNext(limiter).setNext(new ExecutionHandler());
        RecordingClient client = new RecordingClient();

        auth.handle(new LoggingRequestDecorator(
                new MetricsRequestDecorator(new AuthRequest("secret"))), client);

        assertTrue(client.isAuthenticated());
        assertEquals("+OK\r\n", client.output());
    }

    @Test
    void rateLimitIsPerClientAndResetsAtWindowBoundary() throws IOException {
        AtomicLong ticker = new AtomicLong();
        RateLimitHandler limiter = new RateLimitHandler(1, 100, ticker::get);
        limiter.setNext(new ExecutionHandler());
        RecordingClient firstClient = new RecordingClient();
        RecordingClient secondClient = new RecordingClient();

        limiter.handle(new PingRequest(), firstClient);
        limiter.handle(new PingRequest(), firstClient);
        limiter.handle(new PingRequest(), secondClient);

        assertEquals("+PONG\r\n-ERR rate limit exceeded\r\n", firstClient.output());
        assertEquals("+PONG\r\n", secondClient.output());

        ticker.set(100);
        limiter.handle(new PingRequest(), firstClient);
        assertEquals("+PONG\r\n-ERR rate limit exceeded\r\n+PONG\r\n", firstClient.output());
    }

    private static final class RecordingClient extends Client {
        private final List<String> writes = new ArrayList<>();

        private RecordingClient() {
            super(null);
        }

        @Override
        public void write(byte[] bytes) {
            writes.add(new String(bytes, StandardCharsets.UTF_8));
        }

        private String output() {
            return String.join("", writes);
        }

        private void clear() {
            writes.clear();
        }
    }
}
