package requests.chain;

import lombok.extern.slf4j.Slf4j;
import requests.Request;
import requests.model.Client;

import java.io.IOException;

/**
 * Handler that enforces rate limits per client.
 *
 * <p>Currently a placeholder — all requests pass through. In a production
 * system this would track request counts per client and reject requests
 * that exceed the configured threshold.
 */
@Slf4j
public class RateLimitHandler extends AbstractRequestHandler {

    @Override
    public boolean handle(Request request, Client client) throws IOException {
        log.debug("Rate limit check for command: {}", request.getCommand());
        return passToNext(request, client);
    }
}
