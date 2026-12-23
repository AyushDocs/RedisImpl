package requests.master.keys;

import javax.validation.constraints.NotNull;

import repository.RepositoryManager;
import repository.Storage;
import requests.AbstractRequest;
import requests.model.Command;
import requests.model.Response;
import util.RespSerializer;

public class TtlMasterRequest extends AbstractRequest {
    @NotNull
    private final String key;
    private final boolean millis;

    public TtlMasterRequest(String key, boolean millis) {
        super(millis ? Command.of("PTTL") : Command.of("TTL"));
        this.key = key;
        this.millis = millis;
    }

    @Override
    public Response doExecute() {
        Storage<String, String> storage = RepositoryManager.getInstance();
        if (!storage.exists(key)) {
            return new Response(RespSerializer.asInteger(-2));
        }
        Long at = storage.expiryAtMillis(key);
        if (at == null) {
            return new Response(RespSerializer.asInteger(-1));
        }
        long remaining = Math.max(0, at - System.currentTimeMillis());
        long value = millis ? remaining : (remaining + 500) / 1000;
        return new Response(RespSerializer.asInteger(value));
    }
}
