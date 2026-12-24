package requests.commands;

import requests.MasterCommandComponent;
import requests.Command;
import requests.Request;
import requests.RequestCreator;
import requests.master.lists.BLPopMasterRequest;
import requests.master.lists.LPopMasterRequest;
import requests.master.lists.RPopMasterRequest;
import requests.master.lists.LPushMasterRequest;
import requests.master.lists.RPushMasterRequest;

import java.util.List;

import lombok.NoArgsConstructor;

@MasterCommandComponent
@NoArgsConstructor(access = lombok.AccessLevel.PRIVATE)
public final class MasterListCommandServices {

    @Command("RPUSH")
    static final class RPushService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new RPushMasterRequest(items.get(1), items.subList(2, items.size()));
        }
    }

    @Command("LPUSH")
    static final class LPushService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new LPushMasterRequest(items.get(1), items.subList(2, items.size()));
        }
    }

    @Command("LPOP")
    static final class LPopService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new LPopMasterRequest(items.get(1),
                    items.size() == 3 ? Integer.parseInt(items.get(2)) : null);
        }
    }

    @Command("RPOP")
    static final class RPopService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new RPopMasterRequest(items.get(1),
                    items.size() == 3 ? Integer.parseInt(items.get(2)) : null);
        }
    }

    @Command("BLPOP")
    static final class BLPopService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new BLPopMasterRequest(items.subList(1, items.size() - 1),
                    Long.valueOf(items.get(items.size() - 1)));
        }
    }
}
