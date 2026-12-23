package requests.chain;

import static conf.constants.ErrorConstants.NOAUTH_ERROR;
import static conf.constants.ErrorConstants.WRONG_PASSWORD_ERROR;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import requests.AuthRequest;
import requests.NoAuthRequired;
import requests.Request;
import requests.RequestDecorator;
import requests.model.Client;
import requests.model.Response;
import service.AuthService;

import java.io.IOException;

@Slf4j
@RequiredArgsConstructor
public class PasswordAuthHandlerChain extends AbstractRequestHandlerChain {
    private final AuthService authService;

    @Override
    public boolean doFilter(Request request, Response response, Next next) throws IOException {
        log.debug("Auth check for command: {}", request.getCommand());

        AuthRequest authRequest = getAuthRequest(request);
        if (authRequest != null) {
            if (!authService.authenticate(authRequest.getPassword())) {
                response.setResponse(WRONG_PASSWORD_ERROR);
                return true;
            }
            request.getClient().authenticate();
            return passToNext(request, response, next);
        }

        if (isNoAuthRequired(request)) {
            return passToNext(request, response, next);
        }

        Client client = request.getClient();
        if (!client.isAuthenticated()) {
            response.setResponse(NOAUTH_ERROR);
            return true;
        }
        return passToNext(request, response, next);
    }

    private AuthRequest getAuthRequest(Request request) {
        Request unwrapped = unwrap(request);
        return unwrapped instanceof AuthRequest authRequest ? authRequest : null;
    }

    private boolean isNoAuthRequired(Request request) {
        return unwrap(request) instanceof NoAuthRequired;
    }

    private Request unwrap(Request request) {
        while (request instanceof RequestDecorator decorator) {
            request = decorator.getDelegate();
        }
        return request;
    }
}
