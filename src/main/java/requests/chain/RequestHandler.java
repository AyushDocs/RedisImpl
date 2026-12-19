package requests.chain;

import requests.Request;
import requests.model.Client;

import java.io.IOException;

/**
 * Interface for handlers in the request processing chain.
 *
 * <p>Each handler either processes the request and returns true, or passes
 * it to the next handler in the chain. This decouples cross-cutting concerns
 * (auth, rate limiting, logging) from the actual request execution.
 */
public interface RequestHandler {

    /**
     * Handles the request. Returns true if the request was handled (chain
     * stops), false if it should be passed to the next handler.
     */
    boolean handle(Request request, Client client) throws IOException;

    /**
     * Sets the next handler in the chain and returns it for chaining.
     */
    RequestHandler setNext(RequestHandler next);
}
