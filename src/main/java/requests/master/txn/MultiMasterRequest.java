package requests.master.txn;

import requests.Request;
import requests.model.Client;
import requests.model.Command;
import requests.model.Response;

import java.io.IOException;

import static conf.constants.ErrorConstants.ERROR_INVALID_CLIENT_STATE;
import static conf.constants.ErrorConstants.ERROR_MULTI_NESTED;
import static util.RespConstants.OK_SIMPLE_STRING;

public class MultiMasterRequest implements Request {

    private Client client;

    @Override
    public Client getClient() {
        return client;
    }

    @Override
    public void setClient(Client client) {
        this.client = client;
    }


    public MultiMasterRequest() {
    }

    @Override
    public Command getCommand() {
        return Command.of("MULTI");
    }

    @Override
    public void execute(Client client) throws IOException {
        if (!client.startTransaction()) {
            String error = client.inTransaction() ? ERROR_MULTI_NESTED : ERROR_INVALID_CLIENT_STATE;
            Response response = new Response(error);
            client.write(response.getResponse());
            return;
        }

        Response response = new Response(OK_SIMPLE_STRING);
        client.write(response.getResponse());
    }
}
