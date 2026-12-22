package requests.chain;

import requests.Request;
import requests.model.Client;

import java.io.IOException;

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

    public boolean handle(Request request, Client client) throws IOException {
        return head.handle(request, client);
    }
}
