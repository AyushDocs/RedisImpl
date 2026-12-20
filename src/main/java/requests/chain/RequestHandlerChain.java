package requests.chain;

import requests.Request;
import requests.model.Client;

import java.io.IOException;

/**
 * Assembles and holds the request processing chain.
 *
 * <p>The chain order is:
 * <ol>
 *   <li>AuthHandler — authentication check</li>
 *   <li>RateLimitHandler — rate limiting check</li>
 *   <li>LoggingHandler — command logging</li>
 *   <li>ValidationHandler — request validation</li>
 *   <li>ExecutionHandler — actual request execution (terminal)</li>
 * </ol>
 *
 * <p>Handlers can be added, removed, or reordered without changing the
 * individual handler implementations.
 */
public class RequestHandlerChain {

    private final RequestHandler head;

    public RequestHandlerChain() {
        RateLimitHandler rateLimit = new RateLimitHandler();
        RequestHandler auth = new AuthHandler(System.getenv("REDIS_PASSWORD"), rateLimit);
        RequestHandler logging = new LoggingHandler();
        RequestHandler validation = new ValidationHandler();
        RequestHandler execution = new ExecutionHandler();

        auth.setNext(rateLimit).setNext(logging).setNext(validation).setNext(execution);
        this.head = auth;
    }

    /**
     * Processes a request through the entire chain.
     *
     * @param request the request to process
     * @param client  the client connection
     * @return true if the request was handled by the chain
     */
    public boolean handle(Request request, Client client) throws IOException {
        return head.handle(request, client);
    }
}
