package requests.commands;

import requests.CommandContext;
import requests.Component;
import requests.Command;
import requests.PingRequest;
import requests.Request;
import requests.RequestCreator;
import requests.master.pubsub.SubscribeRequest;
import requests.master.pubsub.UnsubscribeRequest;

import java.util.List;

import lombok.NoArgsConstructor;

@Component(contexts = CommandContext.SUBSCRIBER)
@NoArgsConstructor(access = lombok.AccessLevel.PRIVATE)
public final class SubscriberCommandServices {
    // items.get(0) is the command name, items.get(1) is the topic name.
    @Command(value = "SUBSCRIBE", contexts = {
            CommandContext.MASTER, CommandContext.SUBSCRIBER})
    static final class SubscribeService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new SubscribeRequest(items.get(1));
        }
    }

    @Command("UNSUBSCRIBE")
    static final class UnsubscribeService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new UnsubscribeRequest(items.get(1));
        }
    }

    @Command("PING")
    static final class PingService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new PingRequest();
        }
    }
}
