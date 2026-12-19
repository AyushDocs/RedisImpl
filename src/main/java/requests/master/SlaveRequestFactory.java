package requests.master;

import requests.CommandRequest;
import requests.EchoRequest;
import requests.InvalidRequest;
import requests.PingRequest;
import requests.Request;
import requests.RequestCreator;
import requests.UnsupportedRequest;
import requests.master.hashes.HExistsMasterRequest;
import requests.master.hashes.HGetAllMasterRequest;
import requests.master.hashes.HGetMasterRequest;
import requests.master.hashes.HKeysMasterRequest;
import requests.master.hashes.HLenMasterRequest;
import requests.master.hashes.HMGetMasterRequest;
import requests.master.hashes.HValsMasterRequest;
import requests.master.lists.LLenMasterRequest;
import requests.master.lists.LRangeMasterRequest;
import requests.master.strings.GetMasterRequest;
import requests.master.zsets.ZCardMasterRequest;
import requests.master.zsets.ZRangeMasterRequest;
import requests.master.zsets.ZScoreMasterRequest;
import requests.master.zsets.ZScoreMasterRequest;
import requests.model.Command;

import requests.slave.InfoSlaveRequest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Factory for creating slave-side {@link Request} instances.
 *
 * <p>Uses a registry map keyed by {@link Command} instead of a switch
 * statement, so new commands can be registered without modifying the
 * factory class.
 */
public final class SlaveRequestFactory {

    private final Map<Command, RequestCreator> creators;

    public SlaveRequestFactory() {
        this.creators = buildRegistry();
    }

    private static Map<Command, RequestCreator> buildRegistry() {
        Map<Command, RequestCreator> map = new HashMap<>();
        map.put(Command.COMMAND, items -> new CommandRequest());
        map.put(Command.PING, items -> new PingRequest());
        map.put(Command.ECHO, items -> new EchoRequest(items.get(1)));
        map.put(Command.GET, items -> new GetMasterRequest(items.get(1)));
        map.put(Command.LRANGE, items -> new LRangeMasterRequest(items.get(1),
                Integer.parseInt(items.get(2)), Integer.parseInt(items.get(3))));
        map.put(Command.LLEN, items -> new LLenMasterRequest(items.get(1)));
        map.put(Command.HGET, items -> new HGetMasterRequest(items.get(1), items.get(2)));
        map.put(Command.HMGET, items -> new HMGetMasterRequest(items.get(1),
                items.subList(2, items.size())));
        map.put(Command.HGETALL, items -> new HGetAllMasterRequest(items.get(1)));
        map.put(Command.HKEYS, items -> new HKeysMasterRequest(items.get(1)));
        map.put(Command.HVALS, items -> new HValsMasterRequest(items.get(1)));
        map.put(Command.HEXISTS, items -> new HExistsMasterRequest(items.get(1), items.get(2)));
        map.put(Command.HLEN, items -> new HLenMasterRequest(items.get(1)));
        map.put(Command.INFO, items -> new InfoSlaveRequest());
        map.put(Command.ZCARD, items -> new ZCardMasterRequest(items.get(1)));
        map.put(Command.ZSCORE, items -> new ZScoreMasterRequest(items.get(1), items.get(2)));
        map.put(Command.ZRANGE, items -> new ZRangeMasterRequest(items.get(1),
                Integer.parseInt(items.get(2)), Integer.parseInt(items.get(3))));
        return Map.copyOf(map);
    }

    /**
     * Creates a request for the given command and parsed items.
     *
     * @param command the parsed command
     * @param items   the RESP-parsed command arguments
     * @return a new Request, or {@link InvalidRequest} if construction fails,
     *         or {@link UnsupportedRequest} if the command is unknown
     */
    public Request create(Command command, List<String> items) {
        RequestCreator creator = creators.get(command);
        if (creator == null) {
            return new UnsupportedRequest(items);
        }
        try {
            return creator.create(items);
        } catch (RuntimeException e) {
            return new InvalidRequest(items);
        }
    }
}
