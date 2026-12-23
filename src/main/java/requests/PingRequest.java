package requests;

import requests.model.Client;
import requests.model.Command;
import requests.model.Response;
import util.RespSerializer;

import java.io.IOException;
import java.util.List;

import static conf.constants.Constants.PONG;
import static util.RespConstants.PONG_SIMPLE_STRING;

public class PingRequest implements Request {

    private Client client;

    @Override
    public Client getClient() {
        return client;
    }

    @Override
    public void setClient(Client client) {
        this.client = client;
    }

    private final String message;

    public PingRequest() {
        this(null);
    }

    public PingRequest(String message) {
        this.message = message;
    }

    @Override
    public Command getCommand() {
        return Command.of("PING");
    }

    @Override
    public void execute(Client client) throws IOException {
        Response response;
        if (client.inSubscribedMode()) {
            response = new Response(RespSerializer.asArray(List.of(PONG, message == null ? "" : message)));
        } else if (message == null) {
            response = new Response(PONG_SIMPLE_STRING);
        } else {
            response = new Response(RespSerializer.asBulkString(message));
        }

        client.write(response.getResponse());
    }
}
