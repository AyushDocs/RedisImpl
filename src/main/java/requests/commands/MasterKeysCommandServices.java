package requests.commands;

import requests.CommandContext;
import requests.MasterCommandComponent;
import requests.Command;
import requests.Request;
import requests.RequestCreator;
import requests.master.keys.ExpireMasterRequest;
import requests.master.keys.FlushMasterRequest;
import requests.master.keys.PersistMasterRequest;

import java.util.List;

import lombok.NoArgsConstructor;

@MasterCommandComponent
@NoArgsConstructor(access = lombok.AccessLevel.PRIVATE)
public final class MasterKeysCommandServices {

    @Command("FLUSHALL")
    static final class FlushAllService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new FlushMasterRequest(requests.model.Command.of("FLUSHALL"));
        }
    }

    @Command("FLUSHDB")
    static final class FlushDbService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new FlushMasterRequest(requests.model.Command.of("FLUSHDB"));
        }
    }

    @Command("EXPIRE")
    static final class ExpireService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new ExpireMasterRequest(items.get(1),
                    Math.multiplyExact(Long.parseLong(items.get(2)), 1000L), requests.model.Command.of("EXPIRE"));
        }
    }

    @Command("PEXPIRE")
    static final class PExpireService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new ExpireMasterRequest(
                    items.get(1), Long.parseLong(items.get(2)), requests.model.Command.of("PEXPIRE"));
        }
    }

    @Command("PERSIST")
    static final class PersistService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new PersistMasterRequest(items.get(1));
        }
    }
}
