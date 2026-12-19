package requests;

import conf.Configuration;
import requests.master.MasterRequestFactory;
import requests.master.SlaveRequestFactory;
import requests.master.pubsub.SubscriberRequestFactory;
import requests.model.Command;
import requests.slave.repl.AOFRequestFactory;
import requests.slave.repl.ReplicationRequestFactory;

import java.util.List;

/**
 * Facade that composes the domain-specific request factories and optionally
 * wraps created requests with decorators.
 *
 * <p>When {@code ENABLE_DECORATORS} is true, every created request is wrapped
 * with {@link LoggingRequestDecorator} and {@link MetricsRequestDecorator}.
 */
public final class RequestFactory {

    private final MasterRequestFactory masterFactory = new MasterRequestFactory();
    private final SlaveRequestFactory slaveFactory = new SlaveRequestFactory();
    private final SubscriberRequestFactory subscriberFactory = new SubscriberRequestFactory();
    private final ReplicationRequestFactory replicationFactory = new ReplicationRequestFactory();
    private final AOFRequestFactory aofFactory = new AOFRequestFactory();

    private RequestFactory() {
        // utility class - not instantiable
    }

    public static Request createMasterRequest(Command command, List<String> items) {
        return wrap(INSTANCE.masterFactory.create(command, items));
    }

    public static Request createSlaveRequest(Command command, List<String> items) {
        return wrap(INSTANCE.slaveFactory.create(command, items));
    }

    public static Request createSubscriberRequest(Command command, List<String> items) {
        return wrap(INSTANCE.subscriberFactory.create(command, items));
    }

    public static Request createReplicationRequest(Command command, List<String> items) {
        return wrap(INSTANCE.replicationFactory.create(command, items));
    }

    public static Request createAOFRequest(String[] parts) {
        Command command = Command.getCommandByName(parts[0].toUpperCase());
        return wrap(INSTANCE.aofFactory.create(command, parts));
    }

    /**
     * Wraps a request with decorators when enabled.
     */
    private static Request wrap(Request request) {
        if (isDecoratorEnabled()) {
            return new LoggingRequestDecorator(new MetricsRequestDecorator(request));
        }
        return request;
    }

    private static boolean isDecoratorEnabled() {
        return Boolean.parseBoolean(System.getProperty("redis.decorators.enabled", "false"));
    }

    private static final RequestFactory INSTANCE = new RequestFactory();
}
