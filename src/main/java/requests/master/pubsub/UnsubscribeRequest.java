package requests.master.pubsub;

import javax.validation.constraints.NotNull;

import requests.Request;
import requests.model.Client;
import requests.model.Command;
import requests.model.Response;
import service.PubSubManager;
import util.RespSerializer;

import static conf.constants.Constants.UNSUBSCRIBE;

import java.io.IOException;
import java.util.List;

public class UnsubscribeRequest implements Request {

    private Client client;

    @Override
    public Client getClient() {
        return client;
    }

    @Override
    public void setClient(Client client) {
        this.client = client;
    }

    @NotNull
    private final String channelName;

    public UnsubscribeRequest(String channelName) {
        this.channelName = channelName;
    }

    @Override
    public Command getCommand() {
        return Command.of("UNSUBSCRIBE");
    }

    @Override
    public void execute(Client client) throws IOException {
        PubSubManager.getInstance().unsubscribe(channelName, client);

        Response response = new Response(RespSerializer.asArray(
                List.of(UNSUBSCRIBE, channelName, String.valueOf(client.getChannels().size())))
        );
        client.write(response.getResponse());
    }
}

