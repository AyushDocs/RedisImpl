package requests.commands;

import requests.CommandContext;
import requests.Component;
import requests.Command;
import requests.Request;
import requests.RequestCreator;
import requests.slave.InfoSlaveRequest;

import java.util.List;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = lombok.AccessLevel.PRIVATE)
@Component(contexts = CommandContext.SLAVE)
public final class SlaveCommandServices {

    @Command("INFO")
    static final class InfoService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new InfoSlaveRequest();
        }
    }
}
