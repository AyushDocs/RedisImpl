package requests.commands;

import requests.MasterCommandComponent;
import requests.Command;
import requests.Request;
import requests.RequestCreator;
import requests.master.zsets.ZAddMasterRequest;
import requests.master.zsets.ZRankMasterRequest;
import requests.master.zsets.ZRemMasterRequest;

import java.util.List;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = lombok.AccessLevel.PRIVATE)
@MasterCommandComponent
public final class MasterZSetCommandServices {

    @Command("ZADD")
    static final class ZAddService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new ZAddMasterRequest(
                    items.get(1), Double.parseDouble(items.get(2)), items.get(3));
        }
    }

    @Command("ZREM")
    static final class ZRemService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new ZRemMasterRequest(items.get(1), items.get(2));
        }
    }

    @Command("ZRANK")
    static final class ZRankService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new ZRankMasterRequest(items.get(1), items.get(2));
        }
    }
}
