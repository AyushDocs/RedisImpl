package requests.slave.keys;

import javax.validation.constraints.NotNull;

import repository.RepositoryManager;
import requests.Request;
import requests.model.Client;
import requests.model.Command;

public class ExpireSlaveRequest implements Request {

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
    private final long delayMillis;
    private final Long expiryAtMillis;
    private final Command command;

    public ExpireSlaveRequest(String key, long delayMillis) {
        this(key, delayMillis, Command.of("EXPIRE"));
    }

    public ExpireSlaveRequest(String key, long delayMillis, Command command) {
        this.key = key;
        this.delayMillis = delayMillis;
        this.expiryAtMillis = null;
        this.command = command;
    }

    /** Absolute-deadline variant used by AOF replay (PEXPIREAT/EXPIREAT). */
    public ExpireSlaveRequest(String key, long expiryAtMillis, Command command, boolean absolute) {
        this.key = key;
        this.delayMillis = 0;
        this.expiryAtMillis = expiryAtMillis;
        this.command = command;
    }

    @Override
    public Command getCommand() {
        return command;
    }

    @Override
    public void execute(Client client) {
        long delay = expiryAtMillis != null
                ? expiryAtMillis - System.currentTimeMillis()
                : delayMillis;
        RepositoryManager.getInstance().expire(key, delay);
    }
}
