package requests.chain;

import org.junit.jupiter.api.Test;
import requests.AuthRequest;
import requests.ClientRequest;
import requests.LoggingRequestDecorator;
import requests.MetricsRequestDecorator;
import requests.PingRequest;
import requests.Request;
import requests.model.Client;
import requests.master.strings.SetMasterRequest;
import requests.model.Response;
import service.AuthService;
import service.RateLimitService;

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
        RateLimitService rateLimitService = new RateLimitService(10, 1_000, ticker::get);
        RateLimitHandlerChain limiter = new RateLimitHandlerChain(rateLimitService);
        PasswordAuthHandlerChain auth = new PasswordAuthHandlerChain(new AuthService("secret"));
        RequestHandlerChain chain = new RequestHandlerChain(limiter, auth, new ExecutionHandlerChain());
        RecordingClient client = new RecordingClient();

        filter(chain, new PingRequest(), client);
        assertEquals("-NOAUTH Authentication required.\r\n", client.output());

        client.clear();
        filter(chain, new AuthRequest("wrong"), client);
        assertEquals("-WRONGPASS invalid username-password pair\r\n", client.output());
        assertFalse(client.isAuthenticated());

        client.clear();
        filter(chain, new AuthRequest("secret"), client);
        assertEquals("+OK\r\n", client.output());
        assertTrue(client.isAuthenticated());

        client.clear();
        filter(chain, new PingRequest(), client);
        assertEquals("+PONG\r\n", client.output());
    }

    @Test
    void successfulAuthConsumesOnlyOneRequestFromTheRateLimit() throws IOException {
        RateLimitService rateLimitService = new RateLimitService(1, 1_000, () -> 0);
        RateLimitHandlerChain limiter = new RateLimitHandlerChain(rateLimitService);
        PasswordAuthHandlerChain auth = new PasswordAuthHandlerChain(new AuthService("secret"));
        RequestHandlerChain chain = new RequestHandlerChain(limiter, auth, new ExecutionHandlerChain());
        RecordingClient client = new RecordingClient();

        filter(chain, new AuthRequest("secret"), client);

        assertTrue(client.isAuthenticated());
        assertEquals("+OK\r\n", client.output());
    }

    @Test
    void authenticatesDecoratedAuthRequests() throws IOException {
        RateLimitService rateLimitService = new RateLimitService(10, 1_000, () -> 0);
        RateLimitHandlerChain limiter = new RateLimitHandlerChain(rateLimitService);
        PasswordAuthHandlerChain auth = new PasswordAuthHandlerChain(new AuthService("secret"));
        RequestHandlerChain chain = new RequestHandlerChain(limiter, auth, new ExecutionHandlerChain());
        RecordingClient client = new RecordingClient();

        filter(chain, new LoggingRequestDecorator(
                new MetricsRequestDecorator(new AuthRequest("secret"))), client);

        assertTrue(client.isAuthenticated());
        assertEquals("+OK\r\n", client.output());
    }

    @Test
    void noPasswordModeRejectsAuthAndLetsOtherCommandsThrough() throws IOException {
        RateLimitService rateLimitService = new RateLimitService(10, 1_000, () -> 0);
        RateLimitHandlerChain limiter = new RateLimitHandlerChain(rateLimitService);
        NoPasswordAuthHandlerChain auth = new NoPasswordAuthHandlerChain();
        RequestHandlerChain chain = new RequestHandlerChain(limiter, auth, new ExecutionHandlerChain());
        RecordingClient client = new RecordingClient();

        filter(chain, new AuthRequest("secret"), client);
        assertEquals("-ERR AUTH called without any password configured\r\n", client.output());

        client.clear();
        filter(chain, new PingRequest(), client);
        assertEquals("+PONG\r\n", client.output());
    }

    @Test
    void markerRequestsBypassPasswordAuth() throws IOException {
        RateLimitService rateLimitService = new RateLimitService(10, 1_000, () -> 0);
        RateLimitHandlerChain limiter = new RateLimitHandlerChain(rateLimitService);
        PasswordAuthHandlerChain auth = new PasswordAuthHandlerChain(new AuthService("secret"));
        RequestHandlerChain chain = new RequestHandlerChain(limiter, auth, new ExecutionHandlerChain());
        RecordingClient client = new RecordingClient();

        filter(chain, new LoggingRequestDecorator(new ClientRequest("ID")), client);

        assertEquals(":1\r\n", client.output());
    }

    @Test
    void validationHandlerRejectsInvalidRequestData() throws IOException {
        RequestHandlerChain chain = new RequestHandlerChain(
                new ValidationHandlerChain(), new ExecutionHandlerChain());
        RecordingClient client = new RecordingClient();
        Request request = new SetMasterRequest(null, "value", null);
        request.setClient(client);
        Response response = new Response();

        boolean handled = chain.doFilter(request, response);

        assertTrue(handled);
        assertTrue(response.getResponseAsStr().startsWith("-ERR "));
        assertTrue(response.getResponseAsStr().contains("key"));
        assertEquals(response.getResponseAsStr(), client.output());
    }

    @Test
    void factorySelectsImplementationBasedOnPasswordPresence() {
        assertInstanceOf(NoPasswordAuthHandlerChain.class, AuthHandlerChainFactory.create(null));
        assertInstanceOf(NoPasswordAuthHandlerChain.class, AuthHandlerChainFactory.create(""));
        assertInstanceOf(PasswordAuthHandlerChain.class, AuthHandlerChainFactory.create("secret"));
    }

    @Test
    void rateLimitIsPerClientAndResetsAtWindowBoundary() throws IOException {
        AtomicLong ticker = new AtomicLong();
        RateLimitService rateLimitService = new RateLimitService(1, 100, ticker::get);
        RateLimitHandlerChain limiter = new RateLimitHandlerChain(rateLimitService);
        RequestHandlerChain chain = new RequestHandlerChain(limiter, new ExecutionHandlerChain());
        RecordingClient firstClient = new RecordingClient();
        RecordingClient secondClient = new RecordingClient();

        filter(chain, new PingRequest(), firstClient);
        filter(chain, new PingRequest(), firstClient);
        filter(chain, new PingRequest(), secondClient);

        assertEquals("+PONG\r\n-ERR rate limit exceeded\r\n", firstClient.output());
        assertEquals("+PONG\r\n", secondClient.output());

        ticker.set(100);
        filter(chain, new PingRequest(), firstClient);
        assertEquals("+PONG\r\n-ERR rate limit exceeded\r\n+PONG\r\n", firstClient.output());
    }

    private static void filter(RequestHandlerChain chain, Request request, Client client) throws IOException {
        request.setClient(client);
        chain.doFilter(request, new Response());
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
