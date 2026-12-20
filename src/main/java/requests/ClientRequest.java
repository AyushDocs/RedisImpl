package requests;

import requests.model.Command;
import requests.model.Response;
import util.RespSerializer;

import java.util.Locale;

import static util.RespConstants.OK_SIMPLE_STRING;

/**
 * Minimal CLIENT stub so modern redis-cli (>= 7.2 sends CLIENT SETINFO on
 * connect) works. Only informational subcommands are answered; stateful
 * ones (SETNAME/ID tracking) are accepted and forgotten.
 */
public class ClientRequest extends AbstractRequest {
    private final String subCommand;

    public ClientRequest(String subCommand) {
        super(Command.CLIENT);
        this.subCommand = subCommand == null ? "" : subCommand.toUpperCase(Locale.ROOT);
    }

    @Override
    public Response doExecute() {
        return switch (subCommand) {
            case "GETNAME" -> new Response(RespSerializer.asBulkString(""));
            case "ID" -> new Response(RespSerializer.asInteger(1));
            case "LIST" -> new Response(RespSerializer.asBulkString(
                    "id=1 addr=127.0.0.1:0 laddr=127.0.0.1:0 fd=1 name= age=0 idle=0 flags=N db=0 sub=0 psub=0 multi=-1 qbuf=0 qbuf-free=0 argv-mem=0 obl=0 oll=0 omem=0 total-in-mem=0 events=r cmd=client user=default redir=-1 resp=2\n"));
            case "INFO" -> new Response(RespSerializer.asBulkString(
                    "id=1 addr=127.0.0.1:0 laddr=127.0.0.1:0 fd=1 name= age=0 idle=0 flags=N db=0 sub=0 psub=0 multi=-1 qbuf=0 qbuf-free=0 argv-mem=0 obl=0 oll=0 omem=0 total-in-mem=0 events=r cmd=client user=default redir=-1 resp=2\n"));
            default -> new Response(OK_SIMPLE_STRING); // SETINFO, SETNAME, ...
        };
    }
}
