package requests.chain;

import requests.Request;
import requests.model.Client;

import java.io.IOException;

public abstract class AbstractRequestHandler implements RequestHandler {

    private RequestHandler next;

    @Override
    public RequestHandler setNext(RequestHandler next) {
        this.next = next;
        return next;
    }

    protected boolean passToNext(Request request, Client client) throws IOException {
        if (next != null) {
            return next.handle(request, client);
        }
        return false;
    }
}
