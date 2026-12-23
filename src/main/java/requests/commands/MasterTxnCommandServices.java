package requests.commands;

import requests.MasterCommandComponent;
import requests.Command;
import requests.Request;
import requests.RequestCreator;
import requests.master.txn.DiscardMasterRequest;
import requests.master.txn.ExecMasterRequest;
import requests.master.txn.MultiMasterRequest;

import java.util.List;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = lombok.AccessLevel.PRIVATE)
@MasterCommandComponent
public final class MasterTxnCommandServices {

    @Command("MULTI")
    static final class MultiService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new MultiMasterRequest();
        }
    }

    @Command("EXEC")
    static final class ExecService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new ExecMasterRequest();
        }
    }

    @Command("DISCARD")
    static final class DiscardService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new DiscardMasterRequest();
        }
    }
}
