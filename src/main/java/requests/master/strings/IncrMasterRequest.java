package requests.master.strings;

import requests.model.Command;

public class IncrMasterRequest extends IncrByMasterRequest {
    public IncrMasterRequest(String key) {
        super(key, 1L, Command.of("INCR"));
    }
}
