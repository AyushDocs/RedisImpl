package requests.master.keys;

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

import static util.RespConstants.OK_SIMPLE_STRING;

/** FLUSHALL and FLUSHDB are identical here: there is only DB 0. */
public class FlushMasterRequest extends AbstractRequest {

    public FlushMasterRequest(Command command) {
        super(command);
    }

    @Override
    public Response doExecute() {
        RepositoryManager.getInstance().flushAll();
        return new Response(OK_SIMPLE_STRING);
    }

    @Override
    public void postExecute(Client ignored) {
        List<String> requestParts = List.of(command.getName());
        byte[] request = RespSerializer.asArray(requestParts).getBytes(StandardCharsets.UTF_8);
        MasterReplicationHandler.getInstance().propagateRequests(request);
        AOFPersistenceHandler.getInstance().appendRequest(String.join(" ", requestParts));
    }
}
