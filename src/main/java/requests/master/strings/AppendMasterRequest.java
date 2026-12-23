package requests.master.strings;

import javax.validation.constraints.NotNull;

import repository.RepositoryManager;
import repository.Storage;
import repository.ValueType;
import requests.AbstractRequest;
import requests.model.Client;
import requests.model.Command;
import requests.model.Response;
import service.AOFPersistenceHandler;
import service.MasterReplicationHandler;
import util.RespSerializer;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static conf.constants.ErrorConstants.ERROR_WRONG_TYPE;

public class AppendMasterRequest extends AbstractRequest {
    @NotNull
    private final String key;
    @NotNull
    private final String value;
    private boolean success;

    public AppendMasterRequest(String key, String value) {
        super(Command.of("APPEND"));
        this.key = key;
        this.value = value;
    }

    @Override
    public Response doExecute() {
        Storage<String, String> storage = RepositoryManager.getInstance();
        if (storage.exists(key) && storage.typeOf(key) != ValueType.STRING) {
            return new Response(ERROR_WRONG_TYPE);
        }
        String updated = storage.get(key).orElse("") + value;
        Long expiryAt = storage.expiryAtMillis(key);
        Long remaining = expiryAt == null ? null : Math.max(0L, expiryAt - System.currentTimeMillis());
        storage.set(key, updated, remaining);
        success = true;
        int length = updated.getBytes(StandardCharsets.UTF_8).length;
        return new Response(RespSerializer.asInteger(length));
    }

    @Override
    public void postExecute(Client ignored) {
        if (!success) return;
        List<String> requestParts = List.of(command.getName(), key, value);
        byte[] request = RespSerializer.asArray(requestParts).getBytes(StandardCharsets.UTF_8);
        MasterReplicationHandler.getInstance().propagateRequests(request);
        AOFPersistenceHandler.getInstance().appendRequest(String.join(" ", requestParts));
    }
}
