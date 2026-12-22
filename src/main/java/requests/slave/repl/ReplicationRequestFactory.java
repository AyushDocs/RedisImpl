package requests.slave.repl;

import requests.CommandContext;
import requests.CommandRegistry;
import requests.Request;
import requests.model.Command;

import java.util.List;

public final class ReplicationRequestFactory {
    public Request create(Command command, List<String> items) {
        return CommandRegistry.find(CommandContext.REPLICATION, command)
        .orElseThrow(() -> new IllegalArgumentException("Invalid command " + command))
        .create(items);
    }
}
