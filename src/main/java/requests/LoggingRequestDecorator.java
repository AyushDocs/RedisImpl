package requests;

import lombok.extern.slf4j.Slf4j;
import requests.model.Client;
import requests.model.Command;

import java.io.IOException;

/**
 * Decorator that logs request execution before and after.
 *
 * <p>Useful for debugging and auditing which commands are being executed
 * and whether they completed successfully.
 */
@Slf4j
public class LoggingRequestDecorator extends RequestDecorator {

    public LoggingRequestDecorator(Request delegate) {
        super(delegate);
    }

    @Override
    public void execute(Client client) throws IOException {
        Command command = delegate.getCommand();
        log.info("Executing command: {}", command);
        try {
            delegate.execute(client);
            log.info("Command completed: {}", command);
        } catch (IOException e) {
            log.error("Command failed: {} - {}", command, e.getMessage());
            throw e;
        }
    }
}
