package requests.slave.keys;

import javax.validation.constraints.NotNull;

import repository.RepositoryManager;
import requests.Request;
import requests.model.Client;
import requests.model.Command;

public class PersistSlaveRequest implements Request {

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
    private final String key;

    public PersistSlaveRequest(String key) {
        this.key = key;
    }

    @Override
    public Command getCommand() {
        return Command.of("PERSIST");
    }

    @Override
    public void execute(Client client) {
        RepositoryManager.getInstance().persist(key);
    }
}
