package requests.master;

import requests.ClientRequest;
import requests.CommandRequest;
import requests.AuthRequest;
import requests.EchoRequest;
import requests.HelloRequest;
import requests.InvalidRequest;
import requests.PingRequest;
import requests.QuitRequest;
import requests.SelectRequest;
import requests.Request;
import requests.RequestCreator;
import requests.UnsupportedRequest;
import requests.master.InfoMasterRequest;
import requests.master.TypeMasterCommand;
import requests.master.geo.GeoAddMasterRequest;
import requests.master.geo.GeoDistMasterRequest;
import requests.master.geo.GeoPosMasterRequest;
import requests.master.hashes.*;
import requests.master.lists.*;
import requests.master.pubsub.PublishRequest;
import requests.master.pubsub.SubscribeRequest;
import requests.master.pubsub.UnsubscribeRequest;
import requests.master.repl.PSyncMasterRequest;
import requests.master.repl.ReplConfMasterRequest;
import requests.master.streams.XAddMasterRequest;
import requests.master.streams.XRangeMasterRequest;
import requests.master.streams.XReadMasterRequest;
import requests.master.keys.ExistsMasterRequest;
import requests.master.keys.ExpireMasterRequest;
import requests.master.keys.FlushMasterRequest;
import requests.master.keys.KeysMasterRequest;
import requests.master.keys.PersistMasterRequest;
import requests.master.keys.TtlMasterRequest;
import requests.master.strings.AppendMasterRequest;
import requests.master.strings.DelMasterRequest;
import requests.master.strings.GetMasterRequest;
import requests.master.strings.IncrByMasterRequest;
import requests.master.strings.IncrMasterRequest;
import requests.master.strings.MGetMasterRequest;
import requests.master.strings.MSetMasterRequest;
import requests.master.strings.SetMasterRequest;
import requests.master.strings.StrLenMasterRequest;
import requests.master.txn.DiscardMasterRequest;
import requests.master.txn.ExecMasterRequest;
import requests.master.txn.MultiMasterRequest;
import requests.master.zsets.*;
import requests.model.Command;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Factory for creating master-side {@link Request} instances.
 *
 * <p>Uses a registry map keyed by {@link Command} instead of a switch
 * statement, so new commands can be registered without modifying this class.
 */
public final class MasterRequestFactory {

    private final Map<Command, RequestCreator> creators;

    public MasterRequestFactory() {
        this.creators = buildRegistry();
    }

    private static Map<Command, RequestCreator> buildRegistry() {
        Map<Command, RequestCreator> map = new HashMap<>();
        map.put(Command.AUTH, items -> new AuthRequest(items.get(1)));
        map.put(Command.COMMAND, items -> new CommandRequest());
        map.put(Command.PING, items -> items.size() > 1 ? new PingRequest(items.get(1)) : new PingRequest());
        map.put(Command.QUIT, items -> new QuitRequest());
        map.put(Command.HELLO, items -> new HelloRequest(items.size() > 1 ? items.get(1) : null));
        map.put(Command.CLIENT, items -> new ClientRequest(items.size() > 1 ? items.get(1) : ""));
        map.put(Command.SELECT, items -> new SelectRequest(Integer.parseInt(items.get(1))));
        map.put(Command.ECHO, items -> new EchoRequest(items.get(1)));
        map.put(Command.SET, MasterRequestFactory::createSet);
        map.put(Command.GET, items -> new GetMasterRequest(items.get(1)));
        map.put(Command.DEL, items -> new DelMasterRequest(items.subList(1, items.size())));
        map.put(Command.INCR, items -> new IncrMasterRequest(items.get(1)));
        map.put(Command.INCRBY, items -> new IncrByMasterRequest(items.get(1),
                Long.parseLong(items.get(2)), Command.INCRBY, items.get(2)));
        map.put(Command.DECRBY, items -> new IncrByMasterRequest(items.get(1),
                -Long.parseLong(items.get(2)), Command.DECRBY, items.get(2)));
        map.put(Command.APPEND, items -> new AppendMasterRequest(items.get(1), items.get(2)));
        map.put(Command.STRLEN, items -> new StrLenMasterRequest(items.get(1)));
        map.put(Command.MGET, items -> new MGetMasterRequest(items.subList(1, items.size())));
        map.put(Command.MSET, items -> {
            if ((items.size() - 1) % 2 != 0) throw new IllegalArgumentException("MSET needs key/value pairs");
            return new MSetMasterRequest(items.subList(1, items.size()));
        });
        map.put(Command.EXISTS, items -> new ExistsMasterRequest(items.subList(1, items.size())));
        map.put(Command.KEYS, items -> new KeysMasterRequest(items.get(1)));
        map.put(Command.FLUSHALL, items -> new FlushMasterRequest(Command.FLUSHALL));
        map.put(Command.FLUSHDB, items -> new FlushMasterRequest(Command.FLUSHDB));
        map.put(Command.TTL, items -> new TtlMasterRequest(items.get(1), false));
        map.put(Command.PTTL, items -> new TtlMasterRequest(items.get(1), true));
        map.put(Command.EXPIRE, items -> new ExpireMasterRequest(items.get(1),
                Math.multiplyExact(Long.parseLong(items.get(2)), 1000L), Command.EXPIRE));
        map.put(Command.PEXPIRE, items -> new ExpireMasterRequest(items.get(1),
                Long.parseLong(items.get(2)), Command.PEXPIRE));
        map.put(Command.PERSIST, items -> new PersistMasterRequest(items.get(1)));
        map.put(Command.RPUSH, items -> new RPushMasterRequest(items.get(1),
                items.subList(2, items.size())));
        map.put(Command.LPUSH, items -> new LPushMasterRequest(items.get(1),
                items.subList(2, items.size())));
        map.put(Command.LPOP, items -> new LPopMasterRequest(items.get(1),
                items.size() == 3 ? Integer.parseInt(items.get(2)) : null));
        map.put(Command.LRANGE, items -> new LRangeMasterRequest(items.get(1),
                Integer.parseInt(items.get(2)), Integer.parseInt(items.get(3))));
        map.put(Command.LLEN, items -> new LLenMasterRequest(items.get(1)));
        map.put(Command.BLPOP, items -> new BLPopMasterRequest(items.subList(1, items.size() - 1),
                Long.valueOf(items.get(items.size() - 1))));
        map.put(Command.HSET, items -> new HSetMasterRequest(items.get(1),
                items.subList(2, items.size())));
        map.put(Command.HSETNX, items -> new HSetNXMasterRequest(items.get(1), items.get(2), items.get(3)));
        map.put(Command.HGET, items -> new HGetMasterRequest(items.get(1), items.get(2)));
        map.put(Command.HMGET, items -> new HMGetMasterRequest(items.get(1),
                items.subList(2, items.size())));
        map.put(Command.HGETALL, items -> new HGetAllMasterRequest(items.get(1)));
        map.put(Command.HKEYS, items -> new HKeysMasterRequest(items.get(1)));
        map.put(Command.HVALS, items -> new HValsMasterRequest(items.get(1)));
        map.put(Command.HEXISTS, items -> new HExistsMasterRequest(items.get(1), items.get(2)));
        map.put(Command.HLEN, items -> new HLenMasterRequest(items.get(1)));
        map.put(Command.HDEL, items -> new HDelMasterRequest(items.get(1),
                items.subList(2, items.size())));
        map.put(Command.HINCRBY, items -> new HIncrByMasterRequest(items.get(1), items.get(2),
                Integer.parseInt(items.get(3))));
        map.put(Command.INFO, items -> new InfoMasterRequest());
        map.put(Command.REPLCONF, items -> new ReplConfMasterRequest());
        map.put(Command.PSYNC, items -> new PSyncMasterRequest());
        map.put(Command.MULTI, items -> new MultiMasterRequest());
        map.put(Command.EXEC, items -> new ExecMasterRequest());
        map.put(Command.DISCARD, items -> new DiscardMasterRequest());
        map.put(Command.TYPE, items -> new TypeMasterCommand(items.get(1)));
        map.put(Command.XADD, items -> new XAddMasterRequest(items.get(1), items.get(2),
                items.subList(3, items.size())));
        map.put(Command.XRANGE, items -> new XRangeMasterRequest(items.get(1), items.get(2), items.get(3)));
        map.put(Command.XREAD, items -> new XReadMasterRequest(items.subList(2, items.size())));
        map.put(Command.ZADD, items -> new ZAddMasterRequest(items.get(1),
                Double.parseDouble(items.get(2)), items.get(3)));
        map.put(Command.ZREM, items -> new ZRemMasterRequest(items.get(1), items.get(2)));
        map.put(Command.ZRANK, items -> new ZRankMasterRequest(items.get(1), items.get(2)));
        map.put(Command.ZCARD, items -> new ZCardMasterRequest(items.get(1)));
        map.put(Command.ZSCORE, items -> new ZScoreMasterRequest(items.get(1), items.get(2)));
        map.put(Command.ZRANGE, items -> new ZRangeMasterRequest(items.get(1),
                Integer.parseInt(items.get(2)), Integer.parseInt(items.get(3))));
        map.put(Command.SUBSCRIBE, items -> new SubscribeRequest(items.get(1)));
        map.put(Command.PUBLISH, items -> new PublishRequest(items.get(1), items.get(2)));
        map.put(Command.GEOADD, items -> new GeoAddMasterRequest(items.get(1),
                items.subList(2, items.size())));
        map.put(Command.GEOPOS, items -> new GeoPosMasterRequest(items.get(1),
                items.subList(2, items.size())));
        map.put(Command.GEODIST, items -> new GeoDistMasterRequest(items.get(1), items.get(2), items.get(3)));
        return Map.copyOf(map);
    }

    private static SetMasterRequest createSet(List<String> items) {
        Long ttl = null;
        boolean nx = false, xx = false, getOld = false, keepTtl = false;
        for (int i = 3; i < items.size(); i++) {
            switch (items.get(i).toUpperCase(java.util.Locale.ROOT)) {
                case "PX" -> ttl = Long.parseLong(items.get(++i));
                case "EX" -> ttl = Math.multiplyExact(Long.parseLong(items.get(++i)), 1000L);
                case "NX" -> nx = true;
                case "XX" -> xx = true;
                case "GET" -> getOld = true;
                case "KEEPTTL" -> keepTtl = true;
                default -> ttl = Long.parseLong(items.get(i)); // legacy bare-millis form
            }
        }
        return new SetMasterRequest(items.get(1), items.get(2), ttl, nx, xx, getOld, keepTtl);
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
