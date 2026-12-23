package requests.commands;

import requests.MasterCommandComponent;
import requests.Command;
import requests.Request;
import requests.RequestCreator;
import requests.master.hashes.HDelMasterRequest;
import requests.master.hashes.HIncrByMasterRequest;
import requests.master.hashes.HSetMasterRequest;
import requests.master.hashes.HSetNXMasterRequest;

import java.util.List;

import lombok.NoArgsConstructor;

@MasterCommandComponent
@NoArgsConstructor(access = lombok.AccessLevel.PRIVATE)
public final class MasterHashCommandServices {

    @Command("HSET")
    static final class HSetService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new HSetMasterRequest(items.get(1), items.subList(2, items.size()));
        }
    }

    @Command("HSETNX")
    static final class HSetNXService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new HSetNXMasterRequest(items.get(1), items.get(2), items.get(3));
        }
    }

    @Command("HDEL")
    static final class HDelService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new HDelMasterRequest(items.get(1), items.subList(2, items.size()));
        }
    }

    @Command("HINCRBY")
    static final class HIncrByService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new HIncrByMasterRequest(
                    items.get(1), items.get(2), Integer.parseInt(items.get(3)));
        }
    }
}
