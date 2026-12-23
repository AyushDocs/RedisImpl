package requests.chain;

import lombok.extern.slf4j.Slf4j;
import requests.Request;
import requests.model.Response;
import service.CommandExecutor;

import java.io.IOException;

@Slf4j
public class ExecutionHandlerChain extends AbstractRequestHandlerChain {

    @Override
    public boolean doFilter(Request request, Response response, Next next) throws IOException {
        log.debug("Executing command: {}", request.getCommand());
        CommandExecutor.getInstance().execute(request);
        return true;
    }
}
