package requests;

import javax.validation.constraints.NotNull;

import requests.model.Command;
import requests.model.Response;
import util.RespSerializer;

public class EchoRequest extends AbstractRequest {
    @NotNull
    private final String arg;

    public EchoRequest(String arg) {
        super(Command.of("ECHO"));
        this.arg = arg;
    }

    @Override
    public Response doExecute() {
        String response = RespSerializer.asBulkString(arg);
        return new Response(response);
    }
}
