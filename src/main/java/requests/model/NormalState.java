package requests.model;

public class NormalState implements ClientState {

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
        client.setState(new TransactionState());
    }

    @Override
    public void endTransaction(Client client) {
        throw new UnsupportedOperationException("Can't end a transaction when not in one");
    }

    @Override
    public void startSubscription(Client client) {
        client.setState(new SubscribedState());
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
