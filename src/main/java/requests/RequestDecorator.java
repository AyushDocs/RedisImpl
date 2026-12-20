package requests;

import requests.model.Client;
import requests.model.Command;

import java.io.IOException;

/**
 * Base decorator for {@link Request} instances. Wraps another request and
 * delegates all calls to it, allowing subclasses to add behavior before or
 * after the wrapped request executes.
 */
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
