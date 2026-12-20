package requests.slave.strings;

import repository.RepositoryManager;
import repository.Storage;
import requests.Request;
import requests.model.Client;
import requests.model.Command;

public class AppendSlaveRequest implements Request {
    private final String key;
    private final String value;

    public AppendSlaveRequest(String key, String value) {
        this.key = key;
        this.value = value;
    }

    @Override
    public Command getCommand() {
        return Command.APPEND;
    }

    @Override
    public void execute(Client client) {
        Storage<String, String> storage = RepositoryManager.getInstance();
        if (storage.exists(key) && !"string".equals(storage.typeOf(key))) return;
        Long expiryAt = storage.expiryAtMillis(key);
        Long remaining = expiryAt == null ? null : Math.max(0L, expiryAt - System.currentTimeMillis());
        storage.set(key, storage.get(key).orElse("") + value, remaining);
    }
}
