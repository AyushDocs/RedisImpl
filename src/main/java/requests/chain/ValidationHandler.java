package requests.chain;

import requests.Request;
import requests.model.Client;

import java.io.IOException;
import java.util.Objects;

/**
 * Handler that ensures a request and its command are present before execution.
 */
public class ValidationHandler extends AbstractRequestHandler {

    @Override
    public boolean handle(Request request, Client client) throws IOException {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(request.getCommand(), "request command");
        return passToNext(request, client);
    }
}
