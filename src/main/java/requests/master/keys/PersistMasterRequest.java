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

public class PersistMasterRequest extends AbstractRequest {
    @NotNull
    private final String key;
    private boolean success;

    public PersistMasterRequest(String key) {
        super(Command.of("PERSIST"));
        this.key = key;
    }

    @Override
    public Response doExecute() {
        success = RepositoryManager.getInstance().persist(key);
        return new Response(RespSerializer.asInteger(success ? 1 : 0));
    }

    @Override
    public void postExecute(Client ignored) {
        if (!success) return;
        List<String> requestParts = List.of(command.getName(), key);
        byte[] request = RespSerializer.asArray(requestParts).getBytes(StandardCharsets.UTF_8);
        MasterReplicationHandler.getInstance().propagateRequests(request);
        AOFPersistenceHandler.getInstance().appendRequest(String.join(" ", requestParts));
    }
}
