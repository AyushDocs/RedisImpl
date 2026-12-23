package requests.slave.strings;

import requests.model.Command;

public class IncrSlaveRequest extends IncrBySlaveRequest {
    public IncrSlaveRequest(String key) {
        super(key, 1L, Command.of("INCR"));
    }
}
