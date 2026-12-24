package requests.master.strings;

import javax.validation.constraints.NotNull;

import lombok.Builder;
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

import static util.RespConstants.NULL_BULK_STRING;
import static util.RespConstants.OK_SIMPLE_STRING;

public class SetMasterRequest extends AbstractRequest {
    @NotNull
    private final String key;
    @NotNull
    private final String value;
    private final Long timeToExpireInMillis;
    private final boolean nx;
    private final boolean xx;
    private final boolean getOld;
    private final boolean keepTtl;
    private boolean success;
    private Long appliedTtl;

    public SetMasterRequest(String key, String value, Long timeToExpireInMillis) {
        this(key, value, timeToExpireInMillis, false, false, false, false);
    }

    @Builder
    public SetMasterRequest(String key, String value, Long timeToExpireInMillis,
                            boolean nx, boolean xx, boolean getOld, boolean keepTtl) {
        super(Command.of("SET"));
        this.key = key;
        this.value = value;
        this.timeToExpireInMillis = timeToExpireInMillis;
        this.nx = nx;
        this.xx = xx;
        this.getOld = getOld;
        this.keepTtl = keepTtl;
    }

    @Override
    public Response doExecute() {
        Storage<String, String> storage = RepositoryManager.getInstance();
        boolean exists = storage.exists(key);
        Optional<String> oldValue = storage.typeOf(key) == ValueType.STRING ? storage.get(key) : Optional.empty();

        if (nx && exists) {
            return new Response(getOld ? RespSerializer.asBulkString(oldValue.orElse(null)) : NULL_BULK_STRING);
        }
        if (xx && !exists) {
            return new Response(NULL_BULK_STRING);
        }

        Long ttl = timeToExpireInMillis;
        if (ttl == null && keepTtl && exists) {
            Long at = storage.expiryAtMillis(key);
            ttl = at == null ? null : Math.max(0L, at - System.currentTimeMillis());
        }
        storage.set(key, value, ttl);
        appliedTtl = ttl;
        success = true;
        if (getOld) {
            return new Response(RespSerializer.asBulkString(oldValue.orElse(null)));
        }
        return new Response(OK_SIMPLE_STRING);
    }

    @Override
    public void postExecute(Client ignored) {
        if (!success) return;
        List<String> requestParts;
        if (appliedTtl == null) {
            requestParts = List.of(command.getName(), key, value);
        } else {
            requestParts = List.of(command.getName(), key, value, appliedTtl.toString());
        }

        byte[] request = RespSerializer.asArray(requestParts).getBytes(StandardCharsets.UTF_8);
        MasterReplicationHandler.getInstance().propagateRequests(request);
        // AOF logs an absolute PXAT deadline; replication keeps relative TTL.
        Long deadline = RepositoryManager.getInstance().expiryAtMillis(key);
        if (deadline != null) {
            AOFPersistenceHandler.getInstance().appendRequest(
                    List.of(command.getName(), key, value, "PXAT", String.valueOf(deadline)));
        } else {
            AOFPersistenceHandler.getInstance().appendRequest(requestParts);
        }
    }
}
