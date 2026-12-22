package requests.master;

import requests.CommandContext;
import requests.CommandRegistry;
import requests.InvalidRequest;
import requests.Request;
import requests.RequestCreator;
import requests.UnsupportedRequest;
import requests.model.Command;

import java.util.List;
import java.util.Optional;

public final class MasterRequestFactory {
    public Request create(Command command, List<String> items) {
        Optional<RequestCreator> creator = CommandRegistry.find(CommandContext.MASTER, command);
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
