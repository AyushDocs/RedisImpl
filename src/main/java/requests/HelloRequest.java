package requests;

import requests.model.Command;
import requests.model.Response;
import util.RespSerializer;

import java.util.List;

public class HelloRequest extends AbstractRequest implements NoAuthRequired {
    private final boolean resp3;

    public HelloRequest(String version) {
        super(Command.of("HELLO"));
        this.resp3 = "3".equals(version);
    }

    @Override
    public Response doExecute() {
        List<String> pairs = List.of(
                "server", "redis",
                "version", "7.2.0",
                "proto", resp3 ? "3" : "2",
                "id", "1",
                "mode", "standalone",
                "role", "master",
                "modules");
        StringBuilder sb = new StringBuilder();
        sb.append(resp3 ? "%" : "*").append(resp3 ? 7 : 14).append("\r\n");
        for (String part : pairs) {
            sb.append(RespSerializer.asBulkString(part));
        }
        sb.append("*0\r\n"); // empty modules array
        return new Response(sb.toString());
    }
}
