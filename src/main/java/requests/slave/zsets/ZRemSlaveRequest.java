package requests.slave.zsets;

import javax.validation.constraints.NotNull;

import repository.RepositoryManager;
import repository.Storage;
import requests.Request;
import requests.model.Client;
import requests.model.Command;

public class ZRemSlaveRequest implements Request {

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
    private final String zSetKey;
    @NotNull
    private final String member;

    public ZRemSlaveRequest(String zSetKey, String member) {
        this.zSetKey = zSetKey;
        this.member = member;
    }

    @Override
    public Command getCommand() {
        return Command.of("ZREM");
    }

    @Override
    public void execute(Client client) {
        Storage<String, String> storage = RepositoryManager.getInstance();
        storage.zRem(zSetKey, member);
    }
}