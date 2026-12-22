package requests.slave.repl;

import requests.CommandContext;
import requests.CommandRegistry;
import requests.InvalidRequest;
import requests.Request;
import requests.RequestCreator;
import requests.UnsupportedRequest;
import requests.model.Command;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

public final class AOFRequestFactory {
    public Request create(Command command, String[] parts) {
        List<String> items = Arrays.asList(parts);
        Optional<RequestCreator> creator = CommandRegistry.find(CommandContext.AOF, command);
        if (creator.isEmpty()) {
            return new UnsupportedRequest(items);
        }
        try {
            return creator.get().create(items);
        } catch (RuntimeException e) {
            return new InvalidRequest(items);
        }
    }
}
