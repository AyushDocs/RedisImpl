package requests.chain;

import requests.Request;
import requests.model.Client;
import requests.model.Response;
import service.RateLimitService;

import java.io.IOException;
import java.util.List;

public class RequestHandlerChain {

    private final List<RequestHandler> handlers;

    public RequestHandlerChain() {
        this(defaultHandlers());
    }

    public RequestHandlerChain(RequestHandler... handlers) {
        this.handlers = List.of(handlers);
    }

    private static RequestHandler[] defaultHandlers() {
        RateLimitService rateLimitService = new RateLimitService();
        RateLimitHandlerChain rateLimit = new RateLimitHandlerChain(rateLimitService);
        return new RequestHandler[] {
                new RequestLoggingHandlerChain(),
                new ResponseLoggingHandlerChain(),
                rateLimit,
                AuthHandlerChainFactory.create(System.getenv("REDIS_PASSWORD")),
                new ValidationHandlerChain(),
                new ExecutionHandlerChain()
        };
    }

    public boolean doFilter(Request request, Response response) throws IOException {
        boolean handled = doFilter(0, request, response);
        if (!response.isEmpty()) {
            Client client = request.getClient();
            if (client == null) {
                throw new IllegalStateException("Request client must be set before filtering");
            }
            client.write(response.getResponse());
        }
        return handled;
    }

    private boolean doFilter(int index, Request request, Response response) throws IOException {
        if (index >= handlers.size()) {
            return false;
        }
        RequestHandler handler = handlers.get(index);
        RequestHandler.Next next = (req, res) -> doFilter(index + 1, req, res);
        return handler.doFilter(request, response, next);
    }
}
