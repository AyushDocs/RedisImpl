package requests.chain;

import static conf.constants.ErrorConstants.NO_PASSWORD_ERROR;

import lombok.extern.slf4j.Slf4j;
import requests.AuthRequest;
import requests.Request;
import requests.RequestDecorator;
import requests.model.Response;

import java.io.IOException;

@Slf4j
public class NoPasswordAuthHandlerChain extends AbstractRequestHandlerChain {

    public NoPasswordAuthHandlerChain() {
        log.warn("REDIS_PASSWORD is not set; authentication is disabled");
    }

    @Override
    public boolean doFilter(Request request, Response response, Next next) throws IOException {
        log.debug("Auth check for command: {}", request.getCommand());

        AuthRequest authRequest = getAuthRequest(request);
        if (authRequest != null) {
            response.setResponse(NO_PASSWORD_ERROR);
            return true;
        }

        return passToNext(request, response, next);
    }

    private AuthRequest getAuthRequest(Request request) {
        while (request instanceof RequestDecorator decorator) {
            request = decorator.getDelegate();
        }
        return request instanceof AuthRequest authRequest ? authRequest : null;
    }
}
