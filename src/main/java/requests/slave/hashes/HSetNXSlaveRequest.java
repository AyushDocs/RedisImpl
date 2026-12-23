package requests.slave.hashes;

import javax.validation.constraints.NotNull;

import repository.RepositoryManager;
import repository.Storage;
import requests.Request;
import requests.model.Client;
import requests.model.Command;

import java.io.IOException;

public class HSetNXSlaveRequest implements Request {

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
    private final String hashKey;
    @NotNull
    private final String field;
    @NotNull
    private final String value;

    public HSetNXSlaveRequest(String hashKey, String field, String value) {
        this.hashKey = hashKey;
        this.field = field;
        this.value = value;
    }

    @Override
    public Command getCommand() {
        return Command.of("HSETNX");
    }

    @Override
    public void execute(Client client) throws IOException {
        Storage<String, String> storage = RepositoryManager.getInstance();
        storage.hSetNX(hashKey, field, value);
    }
}