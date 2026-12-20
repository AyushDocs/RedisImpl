package requests.master;

import repository.RepositoryManager;
import requests.AbstractRequest;
import requests.model.Command;
import requests.model.Response;

public class TypeMasterCommand extends AbstractRequest {
    private final String key;

    public TypeMasterCommand(String key) {
        super(Command.TYPE);
        this.key = key;
    }

    @Override
    public Response doExecute() {
        String type = RepositoryManager.getInstance().typeOf(key);
        return new Response("+" + type + "\r\n");
    }
}
