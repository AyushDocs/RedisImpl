package requests.commands;

import requests.MasterCommandComponent;
import requests.Command;
import requests.Request;
import requests.RequestCreator;
import requests.master.InfoMasterRequest;
import requests.master.pubsub.PublishRequest;
import requests.master.repl.PSyncMasterRequest;
import requests.master.repl.ReplConfMasterRequest;

import java.util.List;

import lombok.NoArgsConstructor;

@MasterCommandComponent
@NoArgsConstructor(access = lombok.AccessLevel.PRIVATE)
public final class MasterServerCommandServices {

    @Command("INFO")
    static final class InfoService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new InfoMasterRequest();
        }
    }

    @Command("REPLCONF")
    static final class ReplConfService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new ReplConfMasterRequest();
        }
    }

    @Command("PSYNC")
    static final class PSyncService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new PSyncMasterRequest();
        }
    }

    @Command("PUBLISH")
    static final class PublishService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new PublishRequest(items.get(1), items.get(2));
        }
    }
}
