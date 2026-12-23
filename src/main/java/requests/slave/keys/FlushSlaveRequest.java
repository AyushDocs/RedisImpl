package requests.slave.keys;

import repository.RepositoryManager;
import requests.Request;
import requests.model.Client;
import requests.model.Command;

public class FlushSlaveRequest implements Request {

    private Client client;

    @Override
    public Client getClient() {
        return client;
    }

    @Override
    public void setClient(Client client) {
        this.client = client;
    }

    private final Command command;

    public FlushSlaveRequest(Command command) {
        this.command = command;
    }

    @Override
    public Command getCommand() {
        return command;
    }

    @Override
    public void execute(Client client) {
        RepositoryManager.getInstance().flushAll();
    }
}
