package requests.model;

public class BlockedState implements ClientState {

    @Override
    public void blockClient(Client client) {
        // Already blocked - no transition needed
    }

    @Override
    public void unblockClient(Client client) {
        client.setState(new NormalState());
    }

    @Override
    public void startTransaction(Client client) {
        throw new UnsupportedOperationException("Can't start a transaction");
    }

    @Override
    public void endTransaction(Client client) {
        throw new UnsupportedOperationException("Can't end a transaction when not in one");
    }

    @Override
    public void startSubscription(Client client) {
        throw new UnsupportedOperationException("Can't start a subscription");
    }

    @Override
    public void endSubscription(Client client) {
        throw new UnsupportedOperationException("Can't end a subscription when not subscribed");
    }

    @Override
    public boolean inTransaction(Client client) {
        return false;
    }

    @Override
    public boolean inSubscribedMode(Client client) {
        return false;
    }
}
