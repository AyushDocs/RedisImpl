package requests.master.pubsub;

import requests.Request;
import requests.model.Client;
import requests.model.Command;
import requests.model.Response;
import service.PubSubManager;
import util.RespSerializer;

import static conf.constants.Constants.SUBSCRIBE;

import java.io.IOException;
import java.util.List;

public class SubscribeRequest implements Request {
    private final String channelName;

    public SubscribeRequest(String channelName) {
        this.channelName = channelName;
    }

    @Override
    public Command getCommand() {
        return Command.SUBSCRIBE;
    }

    @Override
    public void execute(Client client) throws IOException {
        client.startSubscription();

        PubSubManager.getInstance().subscribe(channelName, client);

        Response response = new Response(RespSerializer.asArray(
                List.of(SUBSCRIBE, channelName, String.valueOf(client.getChannels().size())))
        );

        client.write(response.getResponse());
    }
}
