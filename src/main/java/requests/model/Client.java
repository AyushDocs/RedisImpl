package requests.model;

import requests.Request;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SocketChannel;
import java.util.*;

public class Client {
    private final SocketChannel socketChannel;
    private final ByteBuffer buffer;

    private ClientState state = new NormalState();
    private final List<Request> queuedRequests;
    private final Set<Channel> subscribedChannels;

    public Client(SocketChannel socketChannel) {
        this.socketChannel = socketChannel;
        this.buffer = ByteBuffer.allocate(1024);

        queuedRequests = new LinkedList<>();
        subscribedChannels = new HashSet<>();
    }

    public void write(byte[] bytes) throws IOException {
        socketChannel.write(ByteBuffer.wrap(bytes));
    }

    public int read(ByteBuffer buffer) throws IOException {
        return socketChannel.read(buffer);
    }

    public ByteBuffer getBuffer() {
        return buffer;
    }

    public List<Request> getQueuedRequests() {
        return Collections.unmodifiableList(queuedRequests);
    }

    public void queueRequest(Request request) {
        this.queuedRequests.add(request);
    }

    void setState(ClientState state) {
        this.state = state;
    }

    void clearQueuedRequests() {
        this.queuedRequests.clear();
    }

    public void blockClient() {
        state.blockClient(this);
    }

    public void unblockClient() {
        state.unblockClient(this);
    }

    public void startTransaction() {
        state.startTransaction(this);
    }

    public void endTransaction() {
        state.endTransaction(this);
    }

    public void startSubscription() {
        state.startSubscription(this);
    }

    public void endSubscription() {
        state.endSubscription(this);
    }

    public void subscribeChannel(Channel channel) {
        subscribedChannels.add(channel);
    }

    public void unsubscribeChannel(Channel channel) {
        subscribedChannels.remove(channel);
    }

    public Set<Channel> getChannels() {
        return Collections.unmodifiableSet(subscribedChannels);
    }

    public boolean inTransaction() {
        return state.inTransaction(this);
    }

    public boolean inSubscribedMode() {
        return state.inSubscribedMode(this);
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        return o == this;
    }
}
