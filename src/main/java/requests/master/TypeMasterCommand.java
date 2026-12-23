package requests.master;

import javax.validation.constraints.NotNull;

import repository.RepositoryManager;
import repository.ValueType;
import requests.AbstractRequest;
import requests.model.Command;
import requests.model.Response;

public class TypeMasterCommand extends AbstractRequest {
    @NotNull
    private final String key;

    public TypeMasterCommand(String key) {
        super(Command.of("TYPE"));
        this.key = key;
    }

    @Override
    public Response doExecute() {
        ValueType type = RepositoryManager.getInstance().typeOf(key);
        return new Response("+" + type.wireName() + "\r\n");
    }
}
