package requests.model;

public class SubscribedState implements ClientState {

    @Override
    public void blockClient(Client client) {
        client.setState(new BlockedState());
    }

    @Override
    public void unblockClient(Client client) {
        throw new UnsupportedOperationException("Cannot unblock a client that's not blocked");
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
        // Already subscribed - no transition needed
    }

    @Override
    public void endSubscription(Client client) {
        client.setState(new NormalState());
    }

    @Override
    public boolean inTransaction(Client client) {
        return false;
    }

    @Override
    public boolean inSubscribedMode(Client client) {
        return true;
    }
}
