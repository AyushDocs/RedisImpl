package requests.commands;

import requests.CommandContext;
import requests.Command;
import requests.Component;
import requests.Request;
import requests.RequestCreator;
import requests.slave.strings.SetSlaveRequest;

import java.util.List;

@Component(contexts = CommandContext.AOF)
public final class AofCommandServices {

    private AofCommandServices() {
    }

    @Command("SET")
    static final class SetService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new SetSlaveRequest(items.get(1), items.get(2),
                    items.size() == 3 ? null : Long.parseLong(items.get(3)));
        }
    }
}
