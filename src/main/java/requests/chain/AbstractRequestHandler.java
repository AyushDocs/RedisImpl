package requests.chain;

import requests.Request;
import requests.model.Client;

import java.io.IOException;

/**
 * Base class for request handlers. Holds a reference to the next handler
 * in the chain and provides a default pass-through implementation.
 */
public abstract class AbstractRequestHandler implements RequestHandler {

    private RequestHandler next;

    @Override
    public RequestHandler setNext(RequestHandler next) {
        this.next = next;
        return next;
    }

    /**
     * Passes the request to the next handler in the chain.
     *
     * @return true if the next handler handled the request, false otherwise
     */
    protected boolean passToNext(Request request, Client client) throws IOException {
        if (next != null) {
            return next.handle(request, client);
        }
        return false;
    }
}
