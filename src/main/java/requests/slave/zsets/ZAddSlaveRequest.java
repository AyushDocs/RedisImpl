package requests.slave.zsets;

import javax.validation.constraints.NotNull;

import repository.RepositoryManager;
import repository.Storage;
import requests.Request;
import requests.model.Client;
import requests.model.Command;

public class ZAddSlaveRequest  implements Request {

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
    private final double score;

    public ZAddSlaveRequest(String zSetKey, double score, String member) {
        this.zSetKey = zSetKey;
        this.score = score;
        this.member = member;
    }

    @Override
    public Command getCommand() {
        return Command.of("ZADD");
    }

    @Override
    public void execute(Client client) {
        Storage<String, String> storage = RepositoryManager.getInstance();
        storage.zAdd(zSetKey, member, score);

    }
}