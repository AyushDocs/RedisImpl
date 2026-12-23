package requests.chain;

import static conf.constants.ErrorConstants.RATE_LIMIT_ERROR;

import lombok.extern.slf4j.Slf4j;
import requests.Request;
import requests.model.Client;
import requests.model.Response;
import service.RateLimitService;

import java.io.IOException;

@Slf4j
public class RateLimitHandlerChain extends AbstractRequestHandlerChain {
    private final RateLimitService rateLimitService;

    public RateLimitHandlerChain() {
        this(new RateLimitService());
    }

    public RateLimitHandlerChain(RateLimitService rateLimitService) {
        this.rateLimitService = rateLimitService;
    }

    @Override
    public boolean doFilter(Request request, Response response, Next next) throws IOException {
        Client client = request.getClient();
        if (rateLimitService.admit(client)) 
            return passToNext(request, response, next);
        
        log.debug("Rate limit exceeded for command: {}", request.getCommand());
        response.setResponse(RATE_LIMIT_ERROR);
        return true;
    }
}
