package requests.chain;

import requests.Request;
import requests.model.Client;

import java.io.IOException;
import java.util.Objects;

public class ValidationHandler extends AbstractRequestHandler {

    @Override
    public boolean handle(Request request, Client client) throws IOException {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(request.getCommand(), "request command");
        return passToNext(request, client);
    }
}
