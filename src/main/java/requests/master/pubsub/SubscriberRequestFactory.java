package requests.master.pubsub;

import requests.PingRequest;
import requests.Request;
import requests.RequestCreator;
import requests.UnsupportedRequest;
import requests.model.Command;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Factory for creating subscriber-side {@link Request} instances.
 *
 * <p>Uses a registry map keyed by {@link Command} instead of a switch
 * statement.
 */
public final class SubscriberRequestFactory {

    private final Map<Command, RequestCreator> creators;

    public SubscriberRequestFactory() {
        this.creators = buildRegistry();
    }

    private static Map<Command, RequestCreator> buildRegistry() {
        Map<Command, RequestCreator> map = new HashMap<>();
        map.put(Command.SUBSCRIBE, items -> new SubscribeRequest(items.get(1)));
        map.put(Command.UNSUBSCRIBE, items -> new UnsubscribeRequest(items.get(1)));
        map.put(Command.PSUBSCRIBE, items -> new PingRequest());
        map.put(Command.PUNSUBSCRIBE, items -> new PingRequest());
        map.put(Command.QUIT, items -> new PingRequest());
        map.put(Command.PING, items -> new PingRequest());
        return Map.copyOf(map);
    }

    /**
     * Creates a request for the given command and parsed items.
     *
     * @param command the parsed command
     * @param items   the RESP-parsed command arguments
     * @return a new Request, or {@link UnsupportedRequest} if the command
     *         is unknown
     */
    public Request create(Command command, List<String> items) {
        RequestCreator creator = creators.get(command);
        if (creator == null) {
            return new UnsupportedRequest(items);
        }
        try {
            return creator.create(items);
        } catch (RuntimeException e) {
            return new UnsupportedRequest(items);
        }
    }
}
