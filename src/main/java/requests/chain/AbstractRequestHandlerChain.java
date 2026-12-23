package requests.chain;

import requests.Request;
import requests.model.Response;

import java.io.IOException;

public abstract class AbstractRequestHandlerChain implements RequestHandler {

    protected boolean passToNext(Request request, Response response, Next next) throws IOException {
        return next.doFilter(request, response);
    }
}
