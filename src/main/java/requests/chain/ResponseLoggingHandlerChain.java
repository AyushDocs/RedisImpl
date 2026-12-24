package requests.chain;

import lombok.extern.slf4j.Slf4j;
import requests.Request;
import requests.model.Response;

import java.io.IOException;

@Slf4j
public class ResponseLoggingHandlerChain extends AbstractRequestHandlerChain {

    @Override
    public boolean doFilter(Request request, Response response, Next next) throws IOException {
        try {
            boolean handled = passToNext(request, response, next);
            if (response.isEmpty()) {
                log.debug("Response sent for command: {}", request.getCommand());
            } else {
                log.debug("Response sent for command: {} -> {}", request.getCommand(), response.getResponseAsStr());
            }
            return handled;
        } catch (IOException e) {
            log.error("Response failed for command: {}", request.getCommand(), e);
            throw e;
        }
    }
}
