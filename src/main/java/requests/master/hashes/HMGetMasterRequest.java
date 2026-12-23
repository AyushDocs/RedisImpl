package requests.master.hashes;

import javax.validation.constraints.NotEmpty;

import javax.validation.constraints.NotNull;

import repository.RepositoryManager;
import repository.Storage;
import requests.AbstractRequest;
import requests.model.Command;
import requests.model.Response;
import util.RespSerializer;

import java.util.List;

public class HMGetMasterRequest extends AbstractRequest {
    @NotNull
    private final String hashKey;
    @NotEmpty
    private final List<String> fields;

    public HMGetMasterRequest(String hashKey, List<String> fields) {
        super(Command.of("HMGET"));
        this.hashKey = hashKey;
        this.fields = fields;
    }

    @Override
    public Response doExecute() {
        Storage<String, String> storage = RepositoryManager.getInstance();
        List<String> values = storage.hMGet(hashKey, fields);

        return new Response(RespSerializer.asArray(values));
    }
}
