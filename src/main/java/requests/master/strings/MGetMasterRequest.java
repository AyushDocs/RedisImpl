package requests.master.strings;

import repository.RepositoryManager;
import repository.Storage;
import requests.AbstractRequest;
import requests.model.Command;
import requests.model.Response;
import util.RespSerializer;

import java.util.ArrayList;
import java.util.List;

public class MGetMasterRequest extends AbstractRequest {
    private final List<String> keys;

    public MGetMasterRequest(List<String> keys) {
        super(Command.MGET);
        this.keys = keys;
    }

    @Override
    public Response doExecute() {
        Storage<String, String> storage = RepositoryManager.getInstance();
        List<String> values = new ArrayList<>(keys.size());
        for (String key : keys) {
            // Redis MGET returns nil (not an error) for non-string keys.
            values.add("string".equals(storage.typeOf(key)) ? storage.get(key).orElse(null) : null);
        }
        return new Response(RespSerializer.asArray(values));
    }
}
