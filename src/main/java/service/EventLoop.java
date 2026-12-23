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
import java.nio.ByteBuffer;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.util.Iterator;
import java.util.List;

import lombok.extern.slf4j.Slf4j;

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
                        SocketChannel socketChannel = (SocketChannel) key.channel();
                        Client client = (Client) key.attachment();
                        try {
                            ByteBuffer buffer = client.getBuffer();

                            int read = socketChannel.read(buffer);
                            if (read == -1) {
                                closeClient(key, client);
                                continue;
                            }

                            CommandExecutor.getInstance().lock();
                            try {
                                List<Request> requests;
                                try {
                                    requests = handleRequests(client);
                                } catch (IOException e) {
                                    log.debug("Invalid request from client", e);
                                    closeClient(key, client);
                                    continue;
                                }

                                for (Request request : requests) {
                                    try {
                                        request.setClient(client);
                                        handlerChain.doFilter(request, new Response());
                                    } catch (IOException e) {
                                        log.debug("Client request failed", e);
                                        closeClient(key, client);
                                        break;
                                    }
                                }
                            } finally {
                                CommandExecutor.getInstance().unlock();
                            }
                        } catch (Exception e) {
                            log.debug("Unexpected error while handling client", e);
                            closeClient(key, client);
                        }
                    }
                }
            }
        }
    }

    private List<Request> handleRequests(Client client) throws IOException {
        if (client.inSubscribedMode()) {
            return RequestParser.parseSubscriberRequests(client.getBuffer());
        }
        return RequestParser.parseRequests(client.getBuffer(), conf);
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
