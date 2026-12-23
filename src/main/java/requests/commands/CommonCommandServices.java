package requests.commands;

import requests.AuthRequest;
import requests.ClientRequest;
import requests.CommandContext;
import requests.Component;
import requests.CommandRequest;
import requests.Command;
import requests.EchoRequest;
import requests.HelloRequest;
import requests.PingRequest;
import requests.QuitRequest;
import requests.Request;
import requests.RequestCreator;
import requests.SelectRequest;
import requests.master.TypeMasterCommand;
import requests.master.hashes.HExistsMasterRequest;
import requests.master.hashes.HGetAllMasterRequest;
import requests.master.hashes.HGetMasterRequest;
import requests.master.hashes.HKeysMasterRequest;
import requests.master.hashes.HLenMasterRequest;
import requests.master.hashes.HMGetMasterRequest;
import requests.master.hashes.HValsMasterRequest;
import requests.master.keys.ExistsMasterRequest;
import requests.master.keys.KeysMasterRequest;
import requests.master.keys.TtlMasterRequest;
import requests.master.lists.LLenMasterRequest;
import requests.master.lists.LRangeMasterRequest;
import requests.master.strings.GetMasterRequest;
import requests.master.strings.MGetMasterRequest;
import requests.master.strings.StrLenMasterRequest;
import requests.master.zsets.ZCardMasterRequest;
import requests.master.zsets.ZRangeMasterRequest;
import requests.master.zsets.ZScoreMasterRequest;

import java.util.List;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = lombok.AccessLevel.PRIVATE)
@Component(contexts = {CommandContext.MASTER, CommandContext.SLAVE})
public final class CommonCommandServices {

    @Command("AUTH")
    static final class AuthService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new AuthRequest(items.get(1));
        }
    }

    @Command("COMMAND")
    static final class CommandServiceHandler implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new CommandRequest();
        }
    }

    @Command("PING")
    static final class PingService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return items.size() > 1 ? new PingRequest(items.get(1)) : new PingRequest();
        }
    }

    @Command(value = "QUIT", contexts = {
            CommandContext.MASTER, CommandContext.SLAVE, CommandContext.SUBSCRIBER})
    static final class QuitService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new QuitRequest();
        }
    }

    @Command("HELLO")
    static final class HelloService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new HelloRequest(items.size() > 1 ? items.get(1) : null);
        }
    }

    @Command("CLIENT")
    static final class ClientService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new ClientRequest(items.size() > 1 ? items.get(1) : "");
        }
    }

    @Command("SELECT")
    static final class SelectService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new SelectRequest(Integer.parseInt(items.get(1)));
        }
    }

    @Command("ECHO")
    static final class EchoService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new EchoRequest(items.get(1));
        }
    }

    @Command("GET")
    static final class GetService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new GetMasterRequest(items.get(1));
        }
    }

    @Command("MGET")
    static final class MGetService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new MGetMasterRequest(items.subList(1, items.size()));
        }
    }

    @Command("STRLEN")
    static final class StrLenService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new StrLenMasterRequest(items.get(1));
        }
    }

    @Command("EXISTS")
    static final class ExistsService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new ExistsMasterRequest(items.subList(1, items.size()));
        }
    }

    @Command("KEYS")
    static final class KeysService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new KeysMasterRequest(items.get(1));
        }
    }

    @Command("TTL")
    static final class TtlService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new TtlMasterRequest(items.get(1), false);
        }
    }

    @Command("PTTL")
    static final class PttlService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new TtlMasterRequest(items.get(1), true);
        }
    }

    @Command("TYPE")
    static final class TypeService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new TypeMasterCommand(items.get(1));
        }
    }

    @Command("LRANGE")
    static final class LRangeService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new LRangeMasterRequest(items.get(1),
                    Integer.parseInt(items.get(2)), Integer.parseInt(items.get(3)));
        }
    }

    @Command("LLEN")
    static final class LLenService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new LLenMasterRequest(items.get(1));
        }
    }

    @Command("HGET")
    static final class HGetService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new HGetMasterRequest(items.get(1), items.get(2));
        }
    }

    @Command("HMGET")
    static final class HMGetService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new HMGetMasterRequest(items.get(1), items.subList(2, items.size()));
        }
    }

    @Command("HGETALL")
    static final class HGetAllService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new HGetAllMasterRequest(items.get(1));
        }
    }

    @Command("HKEYS")
    static final class HKeysService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new HKeysMasterRequest(items.get(1));
        }
    }

    @Command("HVALS")
    static final class HValsService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new HValsMasterRequest(items.get(1));
        }
    }

    @Command("HEXISTS")
    static final class HExistsService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new HExistsMasterRequest(items.get(1), items.get(2));
        }
    }

    @Command("HLEN")
    static final class HLenService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new HLenMasterRequest(items.get(1));
        }
    }

    @Command("ZCARD")
    static final class ZCardService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new ZCardMasterRequest(items.get(1));
        }
    }

    @Command("ZSCORE")
    static final class ZScoreService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new ZScoreMasterRequest(items.get(1), items.get(2));
        }
    }

    @Command("ZRANGE")
    static final class ZRangeService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new ZRangeMasterRequest(items.get(1),
                    Integer.parseInt(items.get(2)), Integer.parseInt(items.get(3)));
        }
    }
}
