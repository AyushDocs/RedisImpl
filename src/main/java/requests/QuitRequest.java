package requests;

import requests.model.Client;
import requests.model.Command;
import requests.model.Response;

import java.io.IOException;

import static util.RespConstants.OK_SIMPLE_STRING;

public class QuitRequest implements Request, NoAuthRequired {

    private Client client;

    @Override
    public Client getClient() {
        return client;
    }

    @Override
    public void setClient(Client client) {
        this.client = client;
    }

    @Override
    public Command getCommand() {
        return Command.of("QUIT");
    }

    @Override
    public void execute(Client client) throws IOException {
        client.write(new Response(OK_SIMPLE_STRING).getResponse());
        client.closeConnection();
    }
}
