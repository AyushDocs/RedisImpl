package requests.master.pubsub;

import requests.CommandContext;
import requests.CommandRegistry;
import requests.Request;
import requests.RequestCreator;
import requests.UnsupportedRequest;
import requests.model.Command;

import java.util.List;
import java.util.Optional;

public final class SubscriberRequestFactory {
    public Request create(Command command, List<String> items) {
        Optional<RequestCreator> creator =
                CommandRegistry.find(CommandContext.SUBSCRIBER, command);
        if (creator.isEmpty()) {
            return new UnsupportedRequest(items);
        }
        try {
            return creator.get().create(items);
        } catch (RuntimeException e) {
            return new UnsupportedRequest(items);
        }
    }
}
