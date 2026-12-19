package requests.model;

public class TransactionState implements ClientState {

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
        client.clearQueuedRequests();
        client.setState(new NormalState());
    }

    @Override
    public void startSubscription(Client client) {
        throw new UnsupportedOperationException("Can't start a subscription during a transaction");
    }

    @Override
    public void endSubscription(Client client) {
        throw new UnsupportedOperationException("Can't end a subscription when not subscribed");
    }

    @Override
    public boolean inTransaction(Client client) {
        return true;
    }

    @Override
    public boolean inSubscribedMode(Client client) {
        return false;
    }
}
