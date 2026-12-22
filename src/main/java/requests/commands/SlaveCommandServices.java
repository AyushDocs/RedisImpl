package requests.commands;

import requests.CommandContext;
import requests.Component;
import requests.Command;
import requests.Request;
import requests.RequestCreator;
import requests.slave.InfoSlaveRequest;

import java.util.List;

@Component(contexts = CommandContext.SLAVE)
public final class SlaveCommandServices {

    private SlaveCommandServices() {
    }

    @Command("INFO")
    static final class InfoService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new InfoSlaveRequest();
        }
    }
}
