package requests.master.strings;

import javax.validation.constraints.NotEmpty;

import repository.RepositoryManager;
import repository.Storage;
import requests.AbstractRequest;
import requests.model.Client;
import requests.model.Command;
import requests.model.Response;
import service.AOFPersistenceHandler;
import service.MasterReplicationHandler;
import util.RespSerializer;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static util.RespConstants.OK_SIMPLE_STRING;

public class MSetMasterRequest extends AbstractRequest {
    @NotEmpty
    private final List<String> keysAndValues;

    public MSetMasterRequest(List<String> keysAndValues) {
        super(Command.of("MSET"));
        this.keysAndValues = keysAndValues;
    }

    @Override
    public Response doExecute() {
        Storage<String, String> storage = RepositoryManager.getInstance();
        for (int i = 0; i + 1 < keysAndValues.size(); i += 2) {
            storage.set(keysAndValues.get(i), keysAndValues.get(i + 1), null);
        }
        return new Response(OK_SIMPLE_STRING);
    }

    @Override
    public void postExecute(Client ignored) {
        List<String> requestParts = new ArrayList<>();
        requestParts.add(command.getName());
        requestParts.addAll(keysAndValues);
        byte[] request = RespSerializer.asArray(requestParts).getBytes(StandardCharsets.UTF_8);
        MasterReplicationHandler.getInstance().propagateRequests(request);
        AOFPersistenceHandler.getInstance().appendRequest(String.join(" ", requestParts));
    }
}
