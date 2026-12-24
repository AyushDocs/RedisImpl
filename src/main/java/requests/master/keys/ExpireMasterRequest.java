package requests.master.keys;

import javax.validation.constraints.NotNull;

import repository.RepositoryManager;
import requests.AbstractRequest;
import requests.model.Client;
import requests.model.Command;
import requests.model.Response;
import service.AOFPersistenceHandler;
import service.MasterReplicationHandler;
import util.RespSerializer;

import java.nio.charset.StandardCharsets;
import java.util.List;

public class ExpireMasterRequest extends AbstractRequest {
    @NotNull
    private final String key;
    private final long delayMillis;
    private boolean success;

    public ExpireMasterRequest(String key, long delayMillis) {
        this(key, delayMillis, Command.of("EXPIRE"));
    }

    public ExpireMasterRequest(String key, long delayMillis, Command command) {
        super(command);
        this.key = key;
        this.delayMillis = delayMillis;
    }

    @Override
    public Response doExecute() {
        success = RepositoryManager.getInstance().expire(key, delayMillis);
        return new Response(RespSerializer.asInteger(success ? 1 : 0));
    }

    @Override
    public void postExecute(Client ignored) {
        if (!success) return;
        List<String> requestParts = List.of(command.getName(), key, String.valueOf(delayMillis));
        byte[] request = RespSerializer.asArray(requestParts).getBytes(StandardCharsets.UTF_8);
        MasterReplicationHandler.getInstance().propagateRequests(request);
        // AOF logs the absolute deadline so replay does not drift with restart
        // timing; replication (above) keeps the relative form.
        Long deadline = RepositoryManager.getInstance().expiryAtMillis(key);
        if (deadline != null) {
            AOFPersistenceHandler.getInstance().appendRequest(
                    List.of("PEXPIREAT", key, String.valueOf(deadline)));
        } else {
            AOFPersistenceHandler.getInstance().appendRequest(requestParts);
        }
    }
}
