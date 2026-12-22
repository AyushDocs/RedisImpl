package requests;

import requests.model.Command;
import requests.model.Response;

import static conf.constants.ErrorConstants.ERROR_DB_INDEX_OUT_OF_RANGE;
import static util.RespConstants.OK_SIMPLE_STRING;

public class SelectRequest extends AbstractRequest {
    private final int index;

    public SelectRequest(int index) {
        super(Command.of("SELECT"));
        this.index = index;
    }

    @Override
    public Response doExecute() {
        return new Response(index == 0 ? OK_SIMPLE_STRING : ERROR_DB_INDEX_OUT_OF_RANGE);
    }
}
