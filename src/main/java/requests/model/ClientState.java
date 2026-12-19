package requests.model;

import requests.Request;

/**
 * State of a client connection. Encapsulates mode-specific behavior and
 * state transitions so that Client does not need conditional logic for
 * each mode.
 */
public interface ClientState {

    void blockClient(Client client);

    void unblockClient(Client client);

    void startTransaction(Client client);

    void endTransaction(Client client);

    void startSubscription(Client client);

    void endSubscription(Client client);

    boolean inTransaction(Client client);

    boolean inSubscribedMode(Client client);
}
