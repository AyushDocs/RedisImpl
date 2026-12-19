package requests;

import conf.Configuration;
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
import requests.master.strings.DelMasterRequest;
import requests.master.strings.GetMasterRequest;
import requests.master.strings.IncrMasterRequest;
import requests.master.strings.SetMasterRequest;
import requests.master.txn.DiscardMasterRequest;
import requests.master.txn.ExecMasterRequest;
import requests.master.txn.MultiMasterRequest;
import requests.master.zsets.*;
import requests.model.Command;
import requests.slave.InfoSlaveRequest;
import requests.slave.hashes.HDelSlaveRequest;
import requests.slave.hashes.HIncrBySlaveRequest;
import requests.slave.hashes.HSetNXSlaveRequest;
import requests.slave.hashes.HSetSlaveRequest;
import requests.slave.lists.LPopSlaveRequest;
import requests.slave.lists.LPushSlaveRequest;
import requests.slave.lists.RPushSlaveRequest;
import requests.slave.repl.ReplConfSlaveRequest;
import requests.slave.strings.DelSlaveRequest;
import requests.slave.strings.IncrSlaveRequest;
import requests.slave.strings.SetSlaveRequest;
import requests.slave.zsets.ZAddSlaveRequest;
import requests.slave.zsets.ZRemSlaveRequest;

import java.util.List;

/**
 * Factory for creating {@link Request} instances based on the parsed {@link Command}.
 *
 * <p>Centralizes all request instantiation logic (previously scattered across
 * {@code RequestParser}'s switch statements) so that adding a new command only
 * requires touching this single class.
 */
public final class RequestFactory {

    private RequestFactory() {
        // utility class - not instantiable
    }

    /* ------------------------------------------------------------------ */
    /* Master requests                                                    */
    /* ------------------------------------------------------------------ */

    public static Request createMasterRequest(Command command, List<String> items) {
        try {
            return switch (command) {
                case COMMAND -> new CommandRequest();
                case PING -> new PingRequest();
                case ECHO -> new EchoRequest(items.get(1));
                case SET -> new SetMasterRequest(items.get(1), items.get(2),
                        items.size() == 3 ? null : Long.parseLong(items.get(3)));
                case GET -> new GetMasterRequest(items.get(1));
                case DEL -> new DelMasterRequest(items.subList(1, items.size()));
                case INCR -> new IncrMasterRequest(items.get(1));
                case RPUSH -> new RPushMasterRequest(items.get(1), items.subList(2, items.size()));
                case LPUSH -> new LPushMasterRequest(items.get(1), items.subList(2, items.size()));
                case LPOP -> new LPopMasterRequest(items.get(1),
                        items.size() == 3 ? Integer.parseInt(items.get(2)) : null);
                case LRANGE -> new LRangeMasterRequest(items.get(1),
                        Integer.parseInt(items.get(2)), Integer.parseInt(items.get(3)));
                case LLEN -> new LLenMasterRequest(items.get(1));
                case BLPOP -> new BLPopMasterRequest(items.subList(1, items.size() - 1),
                        Long.valueOf(items.get(items.size() - 1)));
                case HSET -> new HSetMasterRequest(items.get(1), items.subList(2, items.size()));
                case HSETNX -> new HSetNXMasterRequest(items.get(1), items.get(2), items.get(3));
                case HGET -> new HGetMasterRequest(items.get(1), items.get(2));
                case HMGET -> new HMGetMasterRequest(items.get(1), items.subList(2, items.size()));
                case HGETALL -> new HGetAllMasterRequest(items.get(1));
                case HKEYS -> new HKeysMasterRequest(items.get(1));
                case HVALS -> new HValsMasterRequest(items.get(1));
                case HEXISTS -> new HExistsMasterRequest(items.get(1), items.get(2));
                case HLEN -> new HLenMasterRequest(items.get(1));
                case HDEL -> new HDelMasterRequest(items.get(1), items.subList(2, items.size()));
                case HINCRBY -> new HIncrByMasterRequest(items.get(1), items.get(2),
                        Integer.parseInt(items.get(3)));
                case INFO -> new InfoMasterRequest();
                case REPLCONF -> new ReplConfMasterRequest();
                case PSYNC -> new PSyncMasterRequest();
                case MULTI -> new MultiMasterRequest();
                case EXEC -> new ExecMasterRequest();
                case DISCARD -> new DiscardMasterRequest();
                case TYPE -> new TypeMasterCommand(items.get(1));
                case XADD -> new XAddMasterRequest(items.get(1), items.get(2), items.subList(3, items.size()));
                case XRANGE -> new XRangeMasterRequest(items.get(1), items.get(2), items.get(3));
                case XREAD -> new XReadMasterRequest(items.subList(2, items.size()));
                case ZADD -> new ZAddMasterRequest(items.get(1), Double.parseDouble(items.get(2)), items.get(3));
                case ZREM -> new ZRemMasterRequest(items.get(1), items.get(2));
                case ZRANK -> new ZRankMasterRequest(items.get(1), items.get(2));
                case ZCARD -> new ZCardMasterRequest(items.get(1));
                case ZSCORE -> new ZScoreMasterRequest(items.get(1), items.get(2));
                case ZRANGE -> new ZRangeMasterRequest(items.get(1),
                        Integer.parseInt(items.get(2)), Integer.parseInt(items.get(3)));
                case SUBSCRIBE -> new SubscribeRequest(items.get(1));
                case PUBLISH -> new PublishRequest(items.get(1), items.get(2));
                case GEOADD -> new GeoAddMasterRequest(items.get(1), items.subList(2, items.size()));
                case GEOPOS -> new GeoPosMasterRequest(items.get(1), items.subList(2, items.size()));
                case GEODIST -> new GeoDistMasterRequest(items.get(1), items.get(2), items.get(3));
                default -> new UnsupportedRequest(items);
            };
        } catch (RuntimeException e) {
            return new InvalidRequest(items);
        }
    }

    /* ------------------------------------------------------------------ */
    /* Slave requests                                                     */
    /* ------------------------------------------------------------------ */

    public static Request createSlaveRequest(Command command, List<String> items) {
        try {
            return switch (command) {
                case COMMAND -> new CommandRequest();
                case PING -> new PingRequest();
                case ECHO -> new EchoRequest(items.get(1));
                case GET -> new GetMasterRequest(items.get(1));
                case LRANGE -> new LRangeMasterRequest(items.get(1),
                        Integer.parseInt(items.get(2)), Integer.parseInt(items.get(3)));
                case LLEN -> new LLenMasterRequest(items.get(1));
                case HGET -> new HGetMasterRequest(items.get(1), items.get(2));
                case HMGET -> new HMGetMasterRequest(items.get(1), items.subList(2, items.size()));
                case HGETALL -> new HGetAllMasterRequest(items.get(1));
                case HKEYS -> new HKeysMasterRequest(items.get(1));
                case HVALS -> new HValsMasterRequest(items.get(1));
                case HEXISTS -> new HExistsMasterRequest(items.get(1), items.get(2));
                case HLEN -> new HLenMasterRequest(items.get(1));
                case INFO -> new InfoSlaveRequest();
                case ZCARD -> new ZCardMasterRequest(items.get(1));
                case ZSCORE -> new ZScoreMasterRequest(items.get(1), items.get(2));
                case ZRANGE -> new ZRangeMasterRequest(items.get(1),
                        Integer.parseInt(items.get(2)), Integer.parseInt(items.get(3)));
                default -> new UnsupportedRequest(items);
            };
        } catch (RuntimeException e) {
            return new InvalidRequest(items);
        }
    }

    /* ------------------------------------------------------------------ */
    /* Subscriber requests                                                */
    /* ------------------------------------------------------------------ */

    public static Request createSubscriberRequest(Command command, List<String> items) {
        return switch (command) {
            case SUBSCRIBE -> new SubscribeRequest(items.get(1));
            case UNSUBSCRIBE -> new UnsubscribeRequest(items.get(1));
            case PSUBSCRIBE, PUNSUBSCRIBE, QUIT, PING -> new PingRequest();
            default -> new UnsupportedRequest(items);
        };
    }

    /* ------------------------------------------------------------------ */
    /* Replication requests                                               */
    /* ------------------------------------------------------------------ */

    public static Request createReplicationRequest(Command command, List<String> items) {
        try {
            return switch (command) {
                case REPLCONF -> new ReplConfSlaveRequest();
                case SET -> new SetSlaveRequest(items.get(1), items.get(2),
                        items.size() == 3 ? null : Long.parseLong(items.get(4)));
                case DEL -> new DelSlaveRequest(items.subList(1, items.size()));
                case INCR -> new IncrSlaveRequest(items.get(1));
                case RPUSH -> new RPushSlaveRequest(items.get(1), items.subList(2, items.size()));
                case LPUSH -> new LPushSlaveRequest(items.get(1), items.subList(2, items.size()));
                case LPOP -> new LPopSlaveRequest(items.get(1),
                        items.size() == 3 ? Integer.parseInt(items.get(2)) : null);
                case HSET -> new HSetSlaveRequest(items.get(1), items.subList(2, items.size()));
                case HSETNX -> new HSetNXSlaveRequest(items.get(1), items.get(2), items.get(3));
                case HDEL -> new HDelSlaveRequest(items.get(1), items.subList(2, items.size()));
                case HINCRBY -> new HIncrBySlaveRequest(items.get(1), items.get(2),
                        Integer.parseInt(items.get(3)));
                case ZADD -> new ZAddSlaveRequest(items.get(1), Double.parseDouble(items.get(2)), items.get(3));
                case ZREM -> new ZRemSlaveRequest(items.get(1), items.get(2));
                default -> throw new IllegalArgumentException("Invalid command " + command);
            };
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Invalid command " + command, e);
        }
    }

    /* ------------------------------------------------------------------ */
    /* AOF requests                                                       */
    /* ------------------------------------------------------------------ */

    public static Request createAOFRequest(String[] parts) {
        Command command = Command.getCommandByName(parts[0].toUpperCase());

        try {
            return switch (command) {
                case SET -> new SetSlaveRequest(parts[1], parts[2],
                        parts.length == 3 ? null : Long.parseLong(parts[3]));
                case DEL -> new DelSlaveRequest(List.of(parts).subList(1, parts.length));
                case INCR -> new IncrSlaveRequest(parts[1]);
                case RPUSH -> new RPushSlaveRequest(parts[1], List.of(parts).subList(2, parts.length));
                case LPUSH -> new LPushSlaveRequest(parts[1], List.of(parts).subList(2, parts.length));
                case LPOP -> new LPopSlaveRequest(parts[1],
                        parts.length == 3 ? Integer.parseInt(parts[2]) : null);
                case HSET -> new HSetSlaveRequest(parts[1], List.of(parts).subList(2, parts.length));
                case HSETNX -> new HSetNXSlaveRequest(parts[1], parts[2], parts[3]);
                case HDEL -> new HDelSlaveRequest(parts[1], List.of(parts).subList(2, parts.length));
                case HINCRBY -> new HIncrBySlaveRequest(parts[1], parts[2], Integer.parseInt(parts[3]));
                case ZADD -> new ZAddSlaveRequest(parts[1], Double.parseDouble(parts[2]), parts[3]);
                case ZREM -> new ZRemSlaveRequest(parts[1], parts[2]);
                default -> new UnsupportedRequest(List.of(parts));
            };
        } catch (RuntimeException e) {
            return new InvalidRequest(List.of(parts));
        }
    }
}
