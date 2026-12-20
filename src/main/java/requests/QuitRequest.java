package requests;

import requests.model.Client;
import requests.model.Command;
import requests.model.Response;

import java.io.IOException;

import static util.RespConstants.OK_SIMPLE_STRING;

/** QUIT always executes immediately, even inside MULTI or subscribed mode. */
public class QuitRequest implements Request {
    @Override
    public Command getCommand() {
        return Command.QUIT;
    }

    @Override
    public void execute(Client client) throws IOException {
        client.write(new Response(OK_SIMPLE_STRING).getResponse());
        client.closeConnection();
    }
}
