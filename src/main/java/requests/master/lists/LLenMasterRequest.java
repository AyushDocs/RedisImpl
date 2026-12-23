package requests.master.lists;

import javax.validation.constraints.NotNull;

import repository.RepositoryManager;
import repository.Storage;
import requests.AbstractRequest;
import requests.model.Command;
import requests.model.Response;
import util.RespSerializer;

public class LLenMasterRequest extends AbstractRequest {
    @NotNull
    private final String listKey;

    public LLenMasterRequest(String listKey) {
        super(Command.of("LLEN"));
        this.listKey = listKey;
    }

    @Override
    public Response doExecute() {
        Storage<String, String> storage = RepositoryManager.getInstance();
        Integer length = storage.lLen(listKey);

        return new Response(RespSerializer.asInteger(length));
    }
}
