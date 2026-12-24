package requests.model;

import requests.Request;
import util.RespSerializer;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.util.*;

import static conf.constants.Constants.MESSAGE;
import static util.RespConstants.INITIAL_FRAME_BUFFER_BYTES;
import static util.RespConstants.MAX_FRAME_BUFFER_BYTES;

public class Client implements Observer {
    private final SocketChannel socketChannel;
    private ByteBuffer buffer;

    private ClientState state = ClientState.NORMAL;
    private boolean authenticated;
    private long requestWindowStartNanos;
    private int requestsInWindow;
    private final List<Request> queuedRequests;
    private final Set<Channel> subscribedChannels;
    private static final int WRITE_BATCH_FLUSH_THRESHOLD_BYTES = 64 * 1024;

    private final java.io.ByteArrayOutputStream pendingWrites = new java.io.ByteArrayOutputStream();
    private boolean batchingWrites;

    public Client(SocketChannel socketChannel) {
        this.socketChannel = socketChannel;
        this.buffer = ByteBuffer.allocate(INITIAL_FRAME_BUFFER_BYTES);

        queuedRequests = new LinkedList<>();
        subscribedChannels = new HashSet<>();
    }

    /**
     * Ensures there is room for at least one more byte in the frame buffer,
     * doubling its capacity up to the hard cap. Returns false if the buffer is
     * full and cannot grow further.
     *
     * The buffer stays in write mode: unread bytes are in [0, position).
     */
    public boolean ensureBufferCapacity() {
        if (buffer.hasRemaining()) {
            return true;
        }
        if (buffer.capacity() >= MAX_FRAME_BUFFER_BYTES) {
            return false;
        }
        int newCapacity = (int) Math.min((long) buffer.capacity() * 2, MAX_FRAME_BUFFER_BYTES);
        ByteBuffer grown = ByteBuffer.allocate(newCapacity);
        buffer.flip();
        grown.put(buffer);
        buffer = grown;
        return true;
    }

    /**
     * Compacts unread bytes to the start of the frame buffer and releases an
     * oversized buffer once it becomes empty.
     */
    public void compactBuffer() {
        buffer.compact();
        if (buffer.position() == 0 && buffer.capacity() > INITIAL_FRAME_BUFFER_BYTES) {
            buffer = ByteBuffer.allocate(INITIAL_FRAME_BUFFER_BYTES);
        }
    }

    /**
     * Writes already-buffered replies in one write-until-complete loop.
     * While a read batch is being processed (see {@link #beginWriteBatch()}),
     * {@link #write} appends to a per-client buffer instead of issuing one
     * socket write per reply; the batch is flushed once at the end.
     */
    public synchronized void beginWriteBatch() {
        batchingWrites = true;
    }

    public synchronized void flushWriteBatch() throws IOException {
        batchingWrites = false;
        flushPendingLocked();
    }

    public synchronized void write(byte[] bytes) throws IOException {
        if (batchingWrites) {
            pendingWrites.write(bytes, 0, bytes.length);
            // Bound the buffered batch (and its latency) on very large replies:
            // flush mid-batch once the threshold is reached, keep batching.
            if (pendingWrites.size() >= WRITE_BATCH_FLUSH_THRESHOLD_BYTES) {
                flushPendingLocked();
            }
            return;
        }
        writeFully(bytes);
    }

    private void flushPendingLocked() throws IOException {
        if (pendingWrites.size() == 0) {
            return;
        }
        byte[] bytes = pendingWrites.toByteArray();
        pendingWrites.reset();
        writeFully(bytes);
    }

    private void writeFully(byte[] bytes) throws IOException {
        ByteBuffer out = ByteBuffer.wrap(bytes);
        while (out.hasRemaining()) {
            socketChannel.write(out);
        }
    }

    public void closeConnection() {
        try {
            flushWriteBatch();
        } catch (IOException ignored) {
            // peer already gone; pending replies cannot be delivered
        }
        try {
            if (socketChannel != null) {
                socketChannel.close();
            }
        } catch (IOException ignored) {
            // peer already gone
        }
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

    void clearQueuedRequests() {
        this.queuedRequests.clear();
    }

    public boolean blockClient() {
        return switch (state) {
            case NORMAL, TRANSACTION, SUBSCRIBED -> {
                state = ClientState.BLOCKED;
                yield true;
            }
            case BLOCKED -> true;
        };
    }

    public boolean unblockClient() {
        return switch (state) {
            case BLOCKED -> {
                state = ClientState.NORMAL;
                yield true;
            }
            default -> false;
        };
    }

    public boolean startTransaction() {
        return switch (state) {
            case NORMAL -> {
                state = ClientState.TRANSACTION;
                yield true;
            }
            default -> false;
        };
    }

    public boolean endTransaction() {
        return switch (state) {
            case TRANSACTION -> {
                clearQueuedRequests();
                state = ClientState.NORMAL;
                yield true;
            }
            default -> false;
        };
    }

    public boolean startSubscription() {
        return switch (state) {
            case NORMAL -> {
                state = ClientState.SUBSCRIBED;
                yield true;
            }
            case SUBSCRIBED -> true;
            default -> false;
        };
    }

    public boolean endSubscription() {
        return switch (state) {
            case SUBSCRIBED -> {
                state = ClientState.NORMAL;
                yield true;
            }
            default -> false;
        };
    }

    public void subscribeChannel(Channel channel) {
        subscribedChannels.add(channel);
    }

    public void unsubscribeChannel(Channel channel) {
        subscribedChannels.remove(channel);
        endSubscriptionIfIdle();
    }

    public Set<Channel> getChannels() {
        return Collections.unmodifiableSet(subscribedChannels);
    }

    public boolean isAuthenticated() {
        return authenticated;
    }

    public void authenticate() {
        authenticated = true;
    }

    public synchronized boolean allowRequest(long nowNanos, int maxRequests, long windowNanos) {
        if (requestsInWindow == 0 || nowNanos - requestWindowStartNanos >= windowNanos) {
            requestWindowStartNanos = nowNanos;
            requestsInWindow = 0;
        }
        if (requestsInWindow >= maxRequests) {
            return false;
        }
        requestsInWindow++;
        return true;
    }

    public void endSubscriptionIfIdle() {
        if (subscribedChannels.isEmpty() && inSubscribedMode()) {
            endSubscription();
        }
    }

    @Override
    public void update(PubSubMessage message) throws IOException {
        String response = RespSerializer.asArray(
                List.of(MESSAGE, message.channel(), message.content()));
        write(response.getBytes(StandardCharsets.UTF_8));
    }

    public boolean inTransaction() {
        return state == ClientState.TRANSACTION;
    }

    public boolean inSubscribedMode() {
        return state == ClientState.SUBSCRIBED;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        return o == this;
    }
}
