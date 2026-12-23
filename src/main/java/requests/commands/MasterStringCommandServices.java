package requests.commands;

import requests.CommandContext;
import requests.MasterCommandComponent;
import requests.Command;
import requests.Request;
import requests.RequestCreator;
import requests.master.strings.AppendMasterRequest;
import requests.master.strings.DelMasterRequest;
import requests.master.strings.IncrByMasterRequest;
import requests.master.strings.IncrMasterRequest;
import requests.master.strings.MSetMasterRequest;
import requests.master.strings.SetMasterRequest;

import java.util.List;
import java.util.Locale;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = lombok.AccessLevel.PRIVATE)
@MasterCommandComponent
public final class MasterStringCommandServices {

    @Command("SET")
    static final class SetService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            SetMasterRequest.SetMasterRequestBuilder builder = SetMasterRequest.builder()
                    .key(items.get(1))
                    .value(items.get(2));
            for (int i = 3; i < items.size(); i++) {
                switch (items.get(i).toUpperCase(Locale.ROOT)) {
                    case "PX" -> builder.timeToExpireInMillis(Long.parseLong(items.get(++i)));
                    case "EX" -> builder.timeToExpireInMillis(
                            Math.multiplyExact(Long.parseLong(items.get(++i)), 1000L));
                    case "NX" -> builder.nx(true);
                    case "XX" -> builder.xx(true);
                    case "GET" -> builder.getOld(true);
                    case "KEEPTTL" -> builder.keepTtl(true);
                    default -> builder.timeToExpireInMillis(Long.parseLong(items.get(i)));
                }
            }
            return builder.build();
        }
    }

    @Command("DEL")
    static final class DelService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new DelMasterRequest(items.subList(1, items.size()));
        }
    }

    @Command("INCR")
    static final class IncrService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new IncrMasterRequest(items.get(1));
        }
    }

    @Command("INCRBY")
    static final class IncrByService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new IncrByMasterRequest(items.get(1), Long.parseLong(items.get(2)),
                    requests.model.Command.of("INCRBY"), items.get(2));
        }
    }

    @Command("DECRBY")
    static final class DecrByService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new IncrByMasterRequest(items.get(1), -Long.parseLong(items.get(2)),
                    requests.model.Command.of("DECRBY"), items.get(2));
        }
    }

    @Command("APPEND")
    static final class AppendService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new AppendMasterRequest(items.get(1), items.get(2));
        }
    }

    @Command("MSET")
    static final class MSetService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            if ((items.size() - 1) % 2 != 0) {
                throw new IllegalArgumentException("MSET needs key/value pairs");
            }
            return new MSetMasterRequest(items.subList(1, items.size()));
        }
    }
}
