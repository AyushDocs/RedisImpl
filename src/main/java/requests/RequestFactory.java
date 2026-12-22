package requests;

import conf.Configuration;
import requests.master.MasterRequestFactory;
import requests.master.SlaveRequestFactory;
import requests.master.pubsub.SubscriberRequestFactory;
import requests.model.Command;
import requests.slave.repl.AOFRequestFactory;
import requests.slave.repl.ReplicationRequestFactory;

import java.util.List;

public final class RequestFactory {

    private final MasterRequestFactory masterFactory = new MasterRequestFactory();
    private final SlaveRequestFactory slaveFactory = new SlaveRequestFactory();
    private final SubscriberRequestFactory subscriberFactory = new SubscriberRequestFactory();
    private final ReplicationRequestFactory replicationFactory = new ReplicationRequestFactory();
    private final AOFRequestFactory aofFactory = new AOFRequestFactory();

    private RequestFactory() {
        // utility class - not instantiable
    }

    public static Request createRequest(
            Configuration configuration,
            Command command,
            List<String> items) {
        Request request = configuration.isMaster()
                ? INSTANCE.masterFactory.create(command, items)
                : INSTANCE.slaveFactory.create(command, items);
        return wrap(request);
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
