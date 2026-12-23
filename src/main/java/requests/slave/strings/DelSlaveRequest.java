package requests.slave.strings;

import javax.validation.constraints.NotEmpty;

import repository.RepositoryManager;
import repository.Storage;
import requests.Request;
import requests.model.Client;
import requests.model.Command;

import java.util.List;

public class DelSlaveRequest implements Request {

    private Client client;

    @Override
    public Client getClient() {
        return client;
    }

    @Override
    public void setClient(Client client) {
        this.client = client;
    }

    @NotEmpty
    private final List<String> keys;

    public DelSlaveRequest(List<String> keys) {
        this.keys = keys;
    }

    @Override
    public Command getCommand() {
        return Command.of("DEL");
    }

    @Override
    public void execute(Client client) {
        Storage<String, String> storage = RepositoryManager.getInstance();
        storage.delete(keys);
    }
}
