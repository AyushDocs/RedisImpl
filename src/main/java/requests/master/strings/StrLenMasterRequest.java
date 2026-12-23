package requests.master.strings;

import javax.validation.constraints.NotNull;

import repository.RepositoryManager;
import repository.Storage;
import repository.ValueType;
import requests.AbstractRequest;
import requests.model.Command;
import requests.model.Response;
import util.RespSerializer;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static conf.constants.ErrorConstants.ERROR_WRONG_TYPE;

public class StrLenMasterRequest extends AbstractRequest {
    @NotNull
    private final String key;

    public StrLenMasterRequest(String key) {
        super(Command.of("STRLEN"));
        this.key = key;
    }

    @Override
    public Response doExecute() {
        Storage<String, String> storage = RepositoryManager.getInstance();
        if (storage.exists(key) && storage.typeOf(key) != ValueType.STRING) {
            return new Response(ERROR_WRONG_TYPE);
        }
        Optional<String> value = storage.get(key);
        int length = value.map(v -> v.getBytes(StandardCharsets.UTF_8).length).orElse(0);
        return new Response(RespSerializer.asInteger(length));
    }
}
