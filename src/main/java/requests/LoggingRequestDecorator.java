package requests;

import lombok.extern.slf4j.Slf4j;
import requests.model.Client;
import requests.model.Command;

import java.io.IOException;

@Slf4j
public class LoggingRequestDecorator extends RequestDecorator {

    public LoggingRequestDecorator(Request delegate) {
        super(delegate);
    }

    @Override
    public void execute(Client client) throws IOException {
        Command command = delegate.getCommand();
        log.debug("Executing command: {}", command);
        try {
            delegate.execute(client);
            log.debug("Command completed: {}", command);
        } catch (IOException e) {
            log.error("Command failed: {} - {}", command, e.getMessage());
            throw e;
        }
    }
}
