package requests;

import requests.model.Client;
import requests.model.Command;

import java.io.IOException;

public interface Request {
    Command getCommand();

    Client getClient();

    void setClient(Client client);

    void execute(Client client) throws IOException;
}
