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
import java.util.Optional;

import static conf.constants.ErrorConstants.ERROR_NOT_AN_INTEGER;
import static conf.constants.ErrorConstants.ERROR_WRONG_TYPE;

public class IncrByMasterRequest extends AbstractRequest {
    @NotNull
    private final String key;
    private final long delta;
    @NotNull
    private final String operand;
    private boolean success;

    public IncrByMasterRequest(String key, long delta, Command command) {
        this(key, delta, command, String.valueOf(Math.abs(delta)));
    }

    public IncrByMasterRequest(String key, long delta, Command command, String operand) {
        super(command);
        this.key = key;
        this.delta = delta;
        this.operand = operand;
    }

    @Override
    public Response doExecute() {
        Storage<String, String> storage = RepositoryManager.getInstance();
        if (storage.exists(key) && storage.typeOf(key) != ValueType.STRING) {
            return new Response(ERROR_WRONG_TYPE);
        }
        Optional<String> current = storage.get(key);
        long base;
        try {
            base = current.isEmpty() ? 0L : Long.parseLong(current.get());
        } catch (NumberFormatException e) {
            return new Response(ERROR_NOT_AN_INTEGER);
        }
        long updated;
        try {
            updated = Math.addExact(base, delta);
        } catch (ArithmeticException e) {
            return new Response(ERROR_NOT_AN_INTEGER);
        }
        Long expiryAt = storage.expiryAtMillis(key);
        Long remaining = expiryAt == null ? null : Math.max(0L, expiryAt - System.currentTimeMillis());
        storage.set(key, String.valueOf(updated), remaining);
        success = true;
        return new Response(RespSerializer.asInteger(updated));
    }

    @Override
    public void postExecute(Client ignored) {
        if (!success) return;
        List<String> requestParts = Command.of("INCR").equals(command)
                ? List.of(command.getName(), key)
                : List.of(command.getName(), key, operand);
        byte[] request = RespSerializer.asArray(requestParts).getBytes(StandardCharsets.UTF_8);
        MasterReplicationHandler.getInstance().propagateRequests(request);
        AOFPersistenceHandler.getInstance().appendRequest(String.join(" ", requestParts));
    }
}
