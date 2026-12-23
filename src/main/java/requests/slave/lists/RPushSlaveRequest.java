package requests.slave.lists;

import javax.validation.constraints.NotEmpty;

import javax.validation.constraints.NotNull;

import repository.RepositoryManager;
import repository.Storage;
import requests.Request;
import requests.model.Client;
import requests.model.Command;

import java.util.List;

public class RPushSlaveRequest implements Request {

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
    @NotEmpty
    private final List<String> elements;

    public RPushSlaveRequest(String listKey, List<String> elements) {
        this.listKey = listKey;
        this.elements = elements;
    }

    @Override
    public Command getCommand() {
        return Command.of("RPUSH");
    }

    @Override
    public void execute(Client client) {
        Storage<String, String> storage = RepositoryManager.getInstance();
        storage.rPush(listKey, elements);
    }
}