package requests;

import javax.validation.constraints.NotNull;

import requests.model.Client;
import requests.model.Command;
import requests.model.Response;

import java.io.IOException;

import lombok.extern.slf4j.Slf4j;

import static util.RespConstants.QUEUED_SIMPLE_STRING;

@Slf4j
public abstract class AbstractRequest implements Request {
    @NotNull
    protected final Command command;
    private Client client;

    protected AbstractRequest(Command command) {
        this.command = command;
    }

    @Override
    public Command getCommand() {
        return command;
    }

    @Override
    public Client getClient() {
        return client;
    }

    @Override
    public void setClient(Client client) {
        this.client = client;
    }

    @Override
    public void execute(Client client) throws IOException {
        if (client.inTransaction()) {
            Response response = new Response(QUEUED_SIMPLE_STRING);
            client.queueRequest(this);
            client.write(response.getResponse());
            return;
        }

        Response response = doExecute();
        client.write(response.getResponse());
        postExecute(client);
    }

    public abstract Response doExecute() throws IOException;

    public void postExecute(Client client) throws IOException {}
}
