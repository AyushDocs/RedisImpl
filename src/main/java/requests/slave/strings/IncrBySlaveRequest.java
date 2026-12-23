package requests.slave.strings;

import javax.validation.constraints.NotNull;

import repository.RepositoryManager;
import repository.Storage;
import repository.ValueType;
import requests.Request;
import requests.model.Client;
import requests.model.Command;

import java.util.Optional;

public class IncrBySlaveRequest implements Request {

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
    private final long delta;
    private final Command command;

    public IncrBySlaveRequest(String key, long delta) {
        this(key, delta, Command.of("INCRBY"));
    }

    public IncrBySlaveRequest(String key, long delta, Command command) {
        this.key = key;
        this.delta = delta;
        this.command = command;
    }

    @Override
    public Command getCommand() {
        return command;
    }

    @Override
    public void execute(Client client) {
        Storage<String, String> storage = RepositoryManager.getInstance();
        if (storage.exists(key) && storage.typeOf(key) != ValueType.STRING) return;
        Optional<String> current = storage.get(key);
        try {
            long base = current.isEmpty() ? 0L : Long.parseLong(current.get());
            Long expiryAt = storage.expiryAtMillis(key);
            Long remaining = expiryAt == null ? null : Math.max(0L, expiryAt - System.currentTimeMillis());
            storage.set(key, String.valueOf(Math.addExact(base, delta)), remaining);
        } catch (NumberFormatException | ArithmeticException ignored) {
            // replicated stream mirrors master state; a mismatch is a no-op here
        }
    }
}
