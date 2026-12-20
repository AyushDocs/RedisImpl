package requests.master.keys;

import repository.RepositoryManager;
import repository.Storage;
import requests.AbstractRequest;
import requests.model.Command;
import requests.model.Response;
import util.RespSerializer;

/** TTL (seconds, rounded down) or PTTL (millis); -2 missing key, -1 no expiry. */
public class TtlMasterRequest extends AbstractRequest {
    private final String key;
    private final boolean millis;

    public TtlMasterRequest(String key, boolean millis) {
        super(millis ? Command.PTTL : Command.TTL);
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
        long value = millis ? remaining : remaining / 1000;
        return new Response(RespSerializer.asInteger((int) value));
    }
}
