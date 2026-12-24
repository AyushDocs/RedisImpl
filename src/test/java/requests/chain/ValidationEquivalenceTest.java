package requests.chain;

import org.junit.jupiter.api.Test;
import requests.AuthRequest;
import requests.EchoRequest;
import requests.Request;
import requests.master.geo.GeoAddMasterRequest;
import requests.master.hashes.HSetMasterRequest;
import requests.master.keys.ExpireMasterRequest;
import requests.master.keys.KeysMasterRequest;
import requests.master.keys.PersistMasterRequest;
import requests.master.keys.TtlMasterRequest;
import requests.master.lists.LPushMasterRequest;
import requests.master.pubsub.PublishRequest;
import requests.master.pubsub.SubscribeRequest;
import requests.master.streams.XAddMasterRequest;
import requests.master.strings.AppendMasterRequest;
import requests.master.strings.GetMasterRequest;
import requests.master.strings.SetMasterRequest;
import requests.model.Client;
import requests.model.Command;
import requests.model.Response;

import javax.validation.ConstraintViolation;
import javax.validation.Validation;
import javax.validation.Validator;
import javax.validation.constraints.Size;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The fast @NotNull path in {@link ValidationHandlerChain} must produce
 * byte-identical error responses to the previous full Bean Validation path
 * for every request type it applies to, and classes with other constraints
 * must still go through full validation.
 */
class ValidationEquivalenceTest {

    private static final Validator HIBERNATE = Validation.buildDefaultValidatorFactory().getValidator();

    private static List<Supplier<Request>> invalidRequests() {
        return List.of(
                () -> new SetMasterRequest(null, "v", null),
                () -> new SetMasterRequest("k", null, null),
                () -> new SetMasterRequest(null, null, null), // two violations, sorted
                () -> new GetMasterRequest(null),
                () -> new AppendMasterRequest(null, "v"),
                () -> new LPushMasterRequest(null, List.of("a")),
                () -> new HSetMasterRequest(null, List.of("f", "v")),
                () -> new ExpireMasterRequest(null, 1000),
                () -> new PersistMasterRequest(null),
                () -> new TtlMasterRequest(null, true),
                () -> new KeysMasterRequest(null),
                () -> new PublishRequest(null, "m"),
                () -> new SubscribeRequest(null),
                () -> new AuthRequest(null),
                () -> new EchoRequest(null),
                () -> new GeoAddMasterRequest(null, List.of("1", "2", "m")),
                () -> new XAddMasterRequest(null, "1-0", List.of("f", "v"))
        );
    }

    @Test
    void invalidInputMessagesMatchFullValidation() throws IOException {
        RequestHandlerChain chain = new RequestHandlerChain(
                new ValidationHandlerChain(), new ExecutionHandlerChain());
        for (Supplier<Request> supplier : invalidRequests()) {
            Request request = supplier.get();
            String expected = fullValidationMessage(request);
            assertTrue(expected.startsWith("-ERR "), "no violations for " + request.getClass());

            RecordingClient client = new RecordingClient();
            request.setClient(client);
            Response response = new Response();
            assertTrue(chain.doFilter(request, response), request.getClass().getSimpleName());
            assertEquals(expected, response.getResponseAsStr(),
                    "message mismatch for " + request.getClass().getSimpleName());
            assertEquals(expected, client.output());
        }
    }

    @Test
    void validRequestPassesThroughUnchanged() throws IOException {
        RequestHandlerChain chain = new RequestHandlerChain(
                new ValidationHandlerChain(), new ExecutionHandlerChain());
        RecordingClient client = new RecordingClient();
        Request request = new requests.PingRequest();
        request.setClient(client);
        chain.doFilter(request, new Response());
        assertEquals("+PONG\r\n", client.output());
    }

    @Test
    void nonNotNullConstraintStillUsesFullValidation() throws IOException {
        // A constraint other than field-level @NotNull must fall back to
        // Bean Validation rather than the fast path.
        Request request = new SizedBean("x");
        String expected = fullValidationMessage(request);
        assertTrue(expected.contains("size must be between"), expected);

        RequestHandlerChain chain = new RequestHandlerChain(
                new ValidationHandlerChain(), new ExecutionHandlerChain());
        RecordingClient client = new RecordingClient();
        request.setClient(client);
        Response response = new Response();
        assertTrue(chain.doFilter(request, response));
        assertEquals(expected, response.getResponseAsStr());
    }

    /** Formats violations exactly as the pre-fast-path handler did. */
    private static String fullValidationMessage(Request request) {
        Set<ConstraintViolation<Request>> violations = HIBERNATE.validate(request);
        String message = violations.stream()
                .sorted(Comparator.comparing(v -> v.getPropertyPath().toString()))
                .map(v -> {
                    String path = v.getPropertyPath().toString();
                    return path.isEmpty() ? v.getMessage() : path + ": " + v.getMessage();
                })
                .collect(Collectors.joining("; "));
        return "-ERR " + message + "\r\n";
    }

    private static final class SizedBean implements Request {
        private Client client;
        @Size(min = 3, max = 5)
        private final String code;

        SizedBean(String code) {
            this.code = code;
        }

        @Override public Command getCommand() { return Command.of("FAKE"); }
        @Override public Client getClient() { return client; }
        @Override public void setClient(Client client) { this.client = client; }
        @Override public void execute(Client client) { /* never reached: validation rejects */ }
    }

    private static final class RecordingClient extends Client {
        private final List<String> writes = new ArrayList<>();

        private RecordingClient() {
            super(null);
        }

        @Override
        public synchronized void write(byte[] bytes) {
            writes.add(new String(bytes, StandardCharsets.UTF_8));
        }

        private String output() {
            return String.join("", writes);
        }
    }
}
