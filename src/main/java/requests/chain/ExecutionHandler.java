package requests.chain;

import lombok.extern.slf4j.Slf4j;
import requests.Request;
import requests.model.Client;

import java.io.IOException;

/**
 * Terminal handler that executes the request. This is the end of the chain —
 * if a request reaches this handler, it is actually executed.
 */
@Slf4j
public class ExecutionHandler extends AbstractRequestHandler {

    @Override
    public boolean handle(Request request, Client client) throws IOException {
        log.debug("Executing command: {}", request.getCommand());
        request.execute(client);
        return true;
    }

    @Override
    public RequestHandler setNext(RequestHandler next) {
        // ExecutionHandler is terminal — ignore attempts to set a next handler
        log.warn("ExecutionHandler is terminal; cannot set a next handler");
        return this;
    }
}
