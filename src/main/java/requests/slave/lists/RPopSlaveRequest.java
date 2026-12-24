package requests.slave.lists;

import javax.validation.constraints.NotNull;

import repository.RepositoryManager;
import repository.Storage;
import requests.Request;
import requests.model.Client;
import requests.model.Command;

import java.util.Objects;

public class RPopSlaveRequest implements Request {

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
    private final String listKey;
    private final Integer count;

    public RPopSlaveRequest(String listKey, Integer count) {
        this.listKey = listKey;
        this.count = count;
    }

    @Override
    public Command getCommand() {
        return Command.of("RPOP");
    }

    @Override
    public void execute(Client client) {
        Storage<String, String> storage = RepositoryManager.getInstance();
        storage.rPop(listKey, Objects.requireNonNullElse(count, 1));
    }
}