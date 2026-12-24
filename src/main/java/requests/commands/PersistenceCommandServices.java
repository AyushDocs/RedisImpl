package requests.commands;

import requests.CommandContext;
import requests.Component;
import requests.Command;
import requests.Request;
import requests.RequestCreator;
import requests.slave.hashes.HDelSlaveRequest;
import requests.slave.hashes.HIncrBySlaveRequest;
import requests.slave.hashes.HSetNXSlaveRequest;
import requests.slave.hashes.HSetSlaveRequest;
import requests.slave.keys.ExpireSlaveRequest;
import requests.slave.keys.FlushSlaveRequest;
import requests.slave.keys.PersistSlaveRequest;
import requests.slave.lists.LPopSlaveRequest;
import requests.slave.lists.RPopSlaveRequest;
import requests.slave.lists.LPushSlaveRequest;
import requests.slave.lists.RPushSlaveRequest;
import requests.slave.strings.AppendSlaveRequest;
import requests.slave.strings.DelSlaveRequest;
import requests.slave.strings.IncrBySlaveRequest;
import requests.slave.strings.IncrSlaveRequest;
import requests.slave.strings.MSetSlaveRequest;
import requests.slave.zsets.ZAddSlaveRequest;
import requests.slave.zsets.ZRemSlaveRequest;

import java.util.List;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = lombok.AccessLevel.PRIVATE)
@Component(contexts = {CommandContext.REPLICATION, CommandContext.AOF})
public final class PersistenceCommandServices {

    @Command("DEL")
    static final class DelService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new DelSlaveRequest(items.subList(1, items.size()));
        }
    }

    @Command("INCR")
    static final class IncrService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new IncrSlaveRequest(items.get(1));
        }
    }

    @Command("INCRBY")
    static final class IncrByService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new IncrBySlaveRequest(
                    items.get(1), Long.parseLong(items.get(2)), requests.model.Command.of("INCRBY"));
        }
    }

    @Command("DECRBY")
    static final class DecrByService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new IncrBySlaveRequest(
                    items.get(1), -Long.parseLong(items.get(2)), requests.model.Command.of("DECRBY"));
        }
    }

    @Command("APPEND")
    static final class AppendService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new AppendSlaveRequest(items.get(1), items.get(2));
        }
    }

    @Command("MSET")
    static final class MSetService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new MSetSlaveRequest(items.subList(1, items.size()));
        }
    }

    @Command("EXPIRE")
    static final class ExpireService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new ExpireSlaveRequest(
                    items.get(1), Long.parseLong(items.get(2)), requests.model.Command.of("EXPIRE"));
        }
    }

    @Command("PEXPIRE")
    static final class PExpireService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new ExpireSlaveRequest(
                    items.get(1), Long.parseLong(items.get(2)), requests.model.Command.of("PEXPIRE"));
        }
    }

    @Command("PEXPIREAT")
    static final class PExpireAtService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new ExpireSlaveRequest(
                    items.get(1), Long.parseLong(items.get(2)),
                    requests.model.Command.of("PEXPIREAT"), true);
        }
    }

    @Command("EXPIREAT")
    static final class ExpireAtService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new ExpireSlaveRequest(
                    items.get(1), Math.multiplyExact(Long.parseLong(items.get(2)), 1000L),
                    requests.model.Command.of("EXPIREAT"), true);
        }
    }

    @Command("PERSIST")
    static final class PersistService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new PersistSlaveRequest(items.get(1));
        }
    }

    @Command("FLUSHALL")
    static final class FlushAllService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new FlushSlaveRequest(requests.model.Command.of("FLUSHALL"));
        }
    }

    @Command("FLUSHDB")
    static final class FlushDbService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new FlushSlaveRequest(requests.model.Command.of("FLUSHDB"));
        }
    }

    @Command("RPUSH")
    static final class RPushService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new RPushSlaveRequest(items.get(1), items.subList(2, items.size()));
        }
    }

    @Command("LPUSH")
    static final class LPushService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new LPushSlaveRequest(items.get(1), items.subList(2, items.size()));
        }
    }

    @Command("LPOP")
    static final class LPopService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new LPopSlaveRequest(items.get(1),
                    items.size() > 2 ? Integer.parseInt(items.get(2)) : null);
        }
    }

    @Command("RPOP")
    static final class RPopService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new RPopSlaveRequest(items.get(1),
                    items.size() > 2 ? Integer.parseInt(items.get(2)) : null);
        }
    }

    @Command("HSET")
    static final class HSetService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new HSetSlaveRequest(items.get(1), items.subList(2, items.size()));
        }
    }

    @Command("HSETNX")
    static final class HSetNXService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new HSetNXSlaveRequest(items.get(1), items.get(2), items.get(3));
        }
    }

    @Command("HDEL")
    static final class HDelService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new HDelSlaveRequest(items.get(1), items.subList(2, items.size()));
        }
    }

    @Command("HINCRBY")
    static final class HIncrByService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new HIncrBySlaveRequest(
                    items.get(1), items.get(2), Integer.parseInt(items.get(3)));
        }
    }

    @Command("ZADD")
    static final class ZAddService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new ZAddSlaveRequest(
                    items.get(1), Double.parseDouble(items.get(2)), items.get(3));
        }
    }

    @Command("ZREM")
    static final class ZRemService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new ZRemSlaveRequest(items.get(1), items.get(2));
        }
    }
}
