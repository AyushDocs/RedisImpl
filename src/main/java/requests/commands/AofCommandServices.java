package requests.commands;

import requests.CommandContext;
import requests.Command;
import requests.Component;
import requests.Request;
import requests.RequestCreator;
import requests.slave.strings.SetSlaveRequest;

import java.util.List;

import lombok.NoArgsConstructor;

@Component(contexts = CommandContext.AOF)
@NoArgsConstructor(access = lombok.AccessLevel.PRIVATE)
public final class AofCommandServices {

    @Command("SET")
    static final class SetService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new SetSlaveRequest(items.get(1), items.get(2),
                    items.size() == 3 ? null : Long.parseLong(items.get(3)));
        }
    }
}
