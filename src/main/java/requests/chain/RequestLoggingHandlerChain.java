package requests.chain;

import lombok.extern.slf4j.Slf4j;
import requests.Request;
import requests.model.Response;

import java.io.IOException;

@Slf4j
public class RequestLoggingHandlerChain extends AbstractRequestHandlerChain {

    @Override
    public boolean doFilter(Request request, Response response, Next next) throws IOException {
        log.debug("Request received: {}", request.getCommand());
        return passToNext(request, response, next);
    }
}
