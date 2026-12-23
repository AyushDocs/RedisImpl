package requests.commands;

import requests.CommandContext;
import requests.MasterCommandComponent;
import requests.Command;
import requests.Request;
import requests.RequestCreator;
import requests.master.streams.XAddMasterRequest;
import requests.master.streams.XRangeMasterRequest;
import requests.master.streams.XReadMasterRequest;

import java.util.List;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = lombok.AccessLevel.PRIVATE)
@MasterCommandComponent
public final class MasterStreamCommandServices {

    @Command("XADD")
    static final class XAddService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new XAddMasterRequest(
                    items.get(1), items.get(2), items.subList(3, items.size()));
        }
    }

    @Command("XRANGE")
    static final class XRangeService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new XRangeMasterRequest(items.get(1), items.get(2), items.get(3));
        }
    }

    @Command("XREAD")
    static final class XReadService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new XReadMasterRequest(items.subList(2, items.size()));
        }
    }
}
