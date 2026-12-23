package requests.master.pubsub;

import javax.validation.constraints.NotNull;

import requests.AbstractRequest;
import requests.model.Client;
import requests.model.Command;
import requests.model.Response;
import service.PubSubManager;
import util.RespSerializer;

public class PublishRequest extends AbstractRequest {
    @NotNull
    private final String channelName;
    @NotNull
    private final String message;

    public PublishRequest(String channelName, String message) {
        super(Command.of("PUBLISH"));
        this.channelName = channelName;
        this.message = message;
    }

    @Override
    public Response doExecute() {
        return new Response(RespSerializer.asInteger(
                PubSubManager.getInstance().getSubscriberCount(channelName)));
    }

    @Override
    public void postExecute(Client client) {
        PubSubManager.getInstance().publish(channelName, message);
    }
}


