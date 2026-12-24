package service;

import conf.Configuration;
import conf.ConfigurationManager;
import repository.RepositoryManager;
import requests.Request;
import requests.chain.RequestHandlerChain;
import requests.model.Client;
import requests.model.Response;
import util.RequestParser;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.util.Iterator;

import lombok.extern.slf4j.Slf4j;

import static util.RespConstants.MAX_FRAME_BUFFER_BYTES;

@Slf4j
public class EventLoop {
    private static EventLoop instance;

    private final Configuration conf;
    private final RequestHandlerChain handlerChain;

    public static EventLoop getInstance() {
        if (instance == null) {
            instance = new EventLoop();
        }

        return instance;
    }

    private EventLoop() {
        this.conf = ConfigurationManager.getInstance().getConfiguration();
        this.handlerChain = new RequestHandlerChain();
    }

    public void start() throws IOException {
        try (Selector selector = Selector.open();
             ServerSocketChannel serverChannel = ServerSocketChannel.open()) {

            serverChannel.bind(new InetSocketAddress(conf.getPort()));
            log.info("Listening on port {}", conf.getPort());
            serverChannel.configureBlocking(false);
            serverChannel.register(selector, SelectionKey.OP_ACCEPT);

            while (true) {
                selector.select(100); // timeout drives the periodic expiry sweep below
                CommandExecutor.getInstance().run(
                        () -> RepositoryManager.getInstance().purgeExpiredKeys());
                Iterator<SelectionKey> keysItr = selector.selectedKeys().iterator();

                while (keysItr.hasNext()) {
                    SelectionKey key = keysItr.next();
                    keysItr.remove();

                    if (key.isAcceptable()) {
                        ServerSocketChannel channel = (ServerSocketChannel) key.channel();

                        SocketChannel socketChannel = channel.accept();
                        socketChannel.configureBlocking(false);
                        socketChannel.register(selector, SelectionKey.OP_READ, new Client(socketChannel));

                        log.info("Client connected: {}", socketChannel.getRemoteAddress());
                    } else if (key.isReadable()) {
                        handleReadable(key);
                    }
                }
            }
        }
    }

    private void handleReadable(SelectionKey key) {
        SocketChannel socketChannel = (SocketChannel) key.channel();
        Client client = (Client) key.attachment();

        try {
            ByteBuffer buffer = client.getBuffer();
            if (!client.ensureBufferCapacity()) {
                log.warn("Closing client: request exceeds maximum frame buffer size of {} bytes",
                        MAX_FRAME_BUFFER_BYTES);
                closeClient(key, client);
                return;
            }

            int read = socketChannel.read(buffer);
            if (read == -1) {
                closeClient(key, client);
                return;
            }
            if (read == 0) {
                return;
            }

            CommandExecutor.getInstance().lock();
            try {
                buffer.flip();
                boolean closeAfterBatch = false;
                try {
                    client.beginWriteBatch();
                    while (buffer.hasRemaining()) {
                        int commandStart = buffer.position();
                        Request request;
                        try {
                            request = client.inSubscribedMode()
                                    ? RequestParser.parseSubscriberRequest(buffer)
                                    : RequestParser.parseRequest(buffer, conf);
                        } catch (BufferUnderflowException e) {
                            // Incomplete frame: keep the bytes from this command onward.
                            buffer.position(commandStart);
                            break;
                        } catch (IOException e) {
                            log.warn("Invalid request from client", e);
                            closeAfterBatch = true;
                            break;
                        }

                        try {
                            request.setClient(client);
                            handlerChain.doFilter(request, new Response());
                        } catch (IOException e) {
                            log.warn("Client request failed", e);
                            closeAfterBatch = true;
                            break;
                        }
                    }
                } finally {
                    // Flush replies batched during this read before any close,
                    // matching the previous one-write-per-reply ordering.
                    try {
                        client.flushWriteBatch();
                    } catch (IOException e) {
                        log.warn("Failed to flush batched replies", e);
                        closeAfterBatch = true;
                    }
                    client.compactBuffer();
                }
                if (closeAfterBatch) {
                    closeClient(key, client);
                }
            } finally {
                CommandExecutor.getInstance().unlock();
            }
        } catch (Exception e) {
            log.warn("Unexpected error while handling client", e);
            closeClient(key, client);
        }
    }

    private void closeClient(SelectionKey key, Client client) {
        CommandExecutor.getInstance().run(() -> {
            PubSubManager.getInstance().disconnect(client);
            key.cancel();
            try {
                key.channel().close();
            } catch (IOException e) {
                log.debug("Failed to close client connection", e);
            }
        });
    }
}
