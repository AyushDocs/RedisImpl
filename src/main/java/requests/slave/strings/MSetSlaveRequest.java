package requests.slave.strings;

import javax.validation.constraints.NotEmpty;

import repository.RepositoryManager;
import repository.Storage;
import requests.Request;
import requests.model.Client;
import requests.model.Command;

import java.util.List;

public class MSetSlaveRequest implements Request {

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
    private final List<String> keysAndValues;

    public MSetSlaveRequest(List<String> keysAndValues) {
        this.keysAndValues = keysAndValues;
    }

    @Override
    public Command getCommand() {
        return Command.of("MSET");
    }

    @Override
    public void execute(Client client) {
        Storage<String, String> storage = RepositoryManager.getInstance();
        for (int i = 0; i + 1 < keysAndValues.size(); i += 2) {
            storage.set(keysAndValues.get(i), keysAndValues.get(i + 1), null);
        }
    }
}
