package requests;

import requests.model.Client;
import requests.model.Command;

import java.io.IOException;

public abstract class RequestDecorator implements Request {

    protected final Request delegate;

    protected RequestDecorator(Request delegate) {
        this.delegate = delegate;
    }

    public Request getDelegate() {
        return delegate;
    }

    @Override
    public Command getCommand() {
        return delegate.getCommand();
    }

    @Override
    public void execute(Client client) throws IOException {
        delegate.execute(client);
    }
}
