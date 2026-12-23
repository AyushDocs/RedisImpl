package requests.commands;

import requests.CommandContext;
import requests.Component;
import requests.Command;
import requests.Request;
import requests.RequestCreator;
import requests.slave.repl.ReplConfSlaveRequest;
import requests.slave.strings.SetSlaveRequest;

import java.util.List;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = lombok.AccessLevel.PRIVATE)
@Component(contexts = CommandContext.REPLICATION)
public final class ReplicationCommandServices {

    @Command("REPLCONF")
    static final class ReplConfService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new ReplConfSlaveRequest();
        }
    }

    @Command("SET")
    static final class SetService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            // Master propagates SET as [SET k v] or [SET k v ttlMillis];
            // tolerate [SET k v PX ttl] too.
            return new SetSlaveRequest(items.get(1), items.get(2),
                    items.size() == 3 ? null
                            : Long.parseLong(items.size() == 4 ? items.get(3) : items.get(4)));
        }
    }
}
