package requests.master.keys;

import javax.validation.constraints.NotEmpty;

import repository.RepositoryManager;
import repository.Storage;
import requests.AbstractRequest;
import requests.model.Command;
import requests.model.Response;
import util.RespSerializer;

import java.util.List;

public class ExistsMasterRequest extends AbstractRequest {
    @NotEmpty
    private final List<String> keys;

    public ExistsMasterRequest(List<String> keys) {
        super(Command.of("EXISTS"));
        this.keys = keys;
    }

    @Override
    public Response doExecute() {
        Storage<String, String> storage = RepositoryManager.getInstance();
        int count = 0;
        for (String key : keys) {
            if (storage.exists(key)) count++;
        }
        return new Response(RespSerializer.asInteger(count));
    }
}
