package requests.slave.strings;

import javax.validation.constraints.NotNull;

import repository.RepositoryManager;
import repository.Storage;
import repository.ValueType;
import requests.Request;
import requests.model.Client;
import requests.model.Command;

public class AppendSlaveRequest implements Request {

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
    @NotNull
    private final String value;

    public AppendSlaveRequest(String key, String value) {
        this.key = key;
        this.value = value;
    }

    @Override
    public Command getCommand() {
        return Command.of("APPEND");
    }

    @Override
    public void execute(Client client) {
        Storage<String, String> storage = RepositoryManager.getInstance();
        if (storage.exists(key) && storage.typeOf(key) != ValueType.STRING) return;
        Long expiryAt = storage.expiryAtMillis(key);
        Long remaining = expiryAt == null ? null : Math.max(0L, expiryAt - System.currentTimeMillis());
        storage.set(key, storage.get(key).orElse("") + value, remaining);
    }
}
