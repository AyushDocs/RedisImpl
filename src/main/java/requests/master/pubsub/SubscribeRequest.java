package requests.master.pubsub;

import javax.validation.constraints.NotNull;

import requests.Request;
import requests.model.Client;
import requests.model.Command;
import requests.model.Response;
import service.PubSubManager;
import util.RespSerializer;

import static conf.constants.Constants.SUBSCRIBE;
import static conf.constants.ErrorConstants.ERROR_INVALID_CLIENT_STATE;

import java.io.IOException;
import java.util.List;

public class SubscribeRequest implements Request {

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

    public SubscribeRequest(String channelName) {
        this.channelName = channelName;
    }

    @Override
    public Command getCommand() {
        return Command.of("SUBSCRIBE");
    }

    @Override
    public void execute(Client client) throws IOException {
        if (!PubSubManager.getInstance().subscribe(channelName, client)) {
            client.write(new Response(ERROR_INVALID_CLIENT_STATE).getResponse());
            return;
        }

        Response response = new Response(RespSerializer.asArray(
                List.of(SUBSCRIBE, channelName, String.valueOf(client.getChannels().size())))
        );

        client.write(response.getResponse());
    }
}
