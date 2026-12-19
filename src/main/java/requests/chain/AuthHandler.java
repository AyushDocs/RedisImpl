package requests.chain;

import lombok.extern.slf4j.Slf4j;
import requests.Request;
import requests.model.Client;

import java.io.IOException;

/**
 * Handler that checks client authentication.
 *
 * <p>Currently a placeholder — all requests pass through. In a production
 * system this would validate AUTH commands and reject unauthenticated
 * clients.
 */
@Slf4j
public class AuthHandler extends AbstractRequestHandler {

    @Override
    public boolean handle(Request request, Client client) throws IOException {
        log.debug("Auth check for command: {}", request.getCommand());
        return passToNext(request, client);
    }
}
