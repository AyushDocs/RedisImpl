package requests.slave.repl;

import requests.InvalidRequest;
import requests.Request;
import requests.RequestCreator;
import requests.model.Command;

import requests.slave.hashes.HDelSlaveRequest;
import requests.slave.hashes.HIncrBySlaveRequest;
import requests.slave.hashes.HSetNXSlaveRequest;
import requests.slave.hashes.HSetSlaveRequest;
import requests.slave.lists.LPopSlaveRequest;
import requests.slave.lists.LPushSlaveRequest;
import requests.slave.lists.RPushSlaveRequest;
import requests.slave.keys.ExpireSlaveRequest;
import requests.slave.keys.FlushSlaveRequest;
import requests.slave.keys.PersistSlaveRequest;
import requests.slave.strings.AppendSlaveRequest;
import requests.slave.strings.DelSlaveRequest;
import requests.slave.strings.IncrBySlaveRequest;
import requests.slave.strings.IncrSlaveRequest;
import requests.slave.strings.MSetSlaveRequest;
import requests.slave.strings.SetSlaveRequest;
import requests.slave.zsets.ZAddSlaveRequest;
import requests.slave.zsets.ZRemSlaveRequest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Factory for creating replication {@link Request} instances.
 *
 * <p>Uses a registry map keyed by {@link Command} instead of a switch
 * statement. Unknown commands throw {@link IllegalArgumentException}
 * since replication requests must always be valid.
 */
public final class ReplicationRequestFactory {

    private final Map<Command, RequestCreator> creators;

    public ReplicationRequestFactory() {
        this.creators = buildRegistry();
    }

    private static Map<Command, RequestCreator> buildRegistry() {
        Map<Command, RequestCreator> map = new HashMap<>();
        map.put(Command.REPLCONF, items -> new ReplConfSlaveRequest());
        // Master propagates SET as [SET k v] or [SET k v ttlMillis]; tolerate [SET k v PX ttl] too.
        map.put(Command.SET, items -> new SetSlaveRequest(items.get(1), items.get(2),
                items.size() == 3 ? null
                        : Long.parseLong(items.size() == 4 ? items.get(3) : items.get(4))));
        map.put(Command.DEL, items -> new DelSlaveRequest(items.subList(1, items.size())));
        map.put(Command.INCR, items -> new IncrSlaveRequest(items.get(1)));
        map.put(Command.INCRBY, items -> new IncrBySlaveRequest(items.get(1),
                Long.parseLong(items.get(2)), Command.INCRBY));
        map.put(Command.DECRBY, items -> new IncrBySlaveRequest(items.get(1),
                -Long.parseLong(items.get(2)), Command.DECRBY));
        map.put(Command.APPEND, items -> new AppendSlaveRequest(items.get(1), items.get(2)));
        map.put(Command.MSET, items -> new MSetSlaveRequest(items.subList(1, items.size())));
        map.put(Command.EXPIRE, items -> new ExpireSlaveRequest(items.get(1),
                Long.parseLong(items.get(2)), Command.EXPIRE));
        map.put(Command.PEXPIRE, items -> new ExpireSlaveRequest(items.get(1),
                Long.parseLong(items.get(2)), Command.PEXPIRE));
        map.put(Command.PERSIST, items -> new PersistSlaveRequest(items.get(1)));
        map.put(Command.FLUSHALL, items -> new FlushSlaveRequest(Command.FLUSHALL));
        map.put(Command.FLUSHDB, items -> new FlushSlaveRequest(Command.FLUSHDB));
        map.put(Command.RPUSH, items -> new RPushSlaveRequest(items.get(1),
                items.subList(2, items.size())));
        map.put(Command.LPUSH, items -> new LPushSlaveRequest(items.get(1),
                items.subList(2, items.size())));
        map.put(Command.LPOP, items -> new LPopSlaveRequest(items.get(1),
                items.size() == 3 ? Integer.parseInt(items.get(2)) : null));
        map.put(Command.HSET, items -> new HSetSlaveRequest(items.get(1),
                items.subList(2, items.size())));
        map.put(Command.HSETNX, items -> new HSetNXSlaveRequest(items.get(1), items.get(2), items.get(3)));
        map.put(Command.HDEL, items -> new HDelSlaveRequest(items.get(1),
                items.subList(2, items.size())));
        map.put(Command.HINCRBY, items -> new HIncrBySlaveRequest(items.get(1), items.get(2),
                Integer.parseInt(items.get(3))));
        map.put(Command.ZADD, items -> new ZAddSlaveRequest(items.get(1),
                Double.parseDouble(items.get(2)), items.get(3)));
        map.put(Command.ZREM, items -> new ZRemSlaveRequest(items.get(1), items.get(2)));
        return Map.copyOf(map);
    }

    /**
     * Creates a request for the given command and parsed items.
     *
     * @param command the parsed command
     * @param items   the RESP-parsed command arguments
     * @return a new Request
     * @throws IllegalArgumentException if the command is unknown or
     *         construction fails
     */
    public Request create(Command command, List<String> items) {
        RequestCreator creator = creators.get(command);
        if (creator == null) {
            throw new IllegalArgumentException("Invalid command " + command);
        }
        try {
            return creator.create(items);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Invalid command " + command, e);
        }
    }
}
