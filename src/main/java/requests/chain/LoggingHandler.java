package requests.chain;

import lombok.extern.slf4j.Slf4j;
import requests.Request;
import requests.model.Client;

import java.io.IOException;

/**
 * Handler that logs each command before passing it down the chain.
 */
@Slf4j
public class LoggingHandler extends AbstractRequestHandler {

    @Override
    public boolean handle(Request request, Client client) throws IOException {
        log.info("Processing command: {}", request.getCommand());
        return passToNext(request, client);
    }
}
