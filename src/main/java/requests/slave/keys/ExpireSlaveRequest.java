package requests.slave.keys;

import javax.validation.constraints.NotNull;
import repository.RepositoryManager;
import requests.Request;
import requests.model.Client;
import requests.model.Command;

public class ExpireSlaveRequest implements Request {
    @NotNull
    private final String key;
    private final long delayMillis;
    private final Command command;

    public ExpireSlaveRequest(String key, long delayMillis) {
        this(key, delayMillis, Command.of("EXPIRE"));
    }

    public ExpireSlaveRequest(String key, long delayMillis, Command command) {
        this.key = key;
        this.delayMillis = delayMillis;
        this.command = command;
    }

    @Override
    public Command getCommand() {
        return command;
    }

    @Override
    public void execute(Client client) {
        RepositoryManager.getInstance().expire(key, delayMillis);
    }
}
