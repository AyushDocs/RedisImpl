package service;

import requests.Request;
import requests.model.Client;

import java.io.IOException;
import java.util.concurrent.locks.ReentrantLock;

import lombok.NoArgsConstructor;

@NoArgsConstructor(access = lombok.AccessLevel.PRIVATE)
public final class CommandExecutor {

    private static final CommandExecutor INSTANCE = new CommandExecutor();

    private final ReentrantLock lock = new ReentrantLock();

    public static CommandExecutor getInstance() {
        return INSTANCE;
    }

    public void execute(Request request) throws IOException {
        execute(request, request.getClient());
    }

    public void execute(Request request, Client client) throws IOException {
        lock.lock();
        try {
            request.execute(client);
        } finally {
            lock.unlock();
        }
    }

    public void run(Runnable action) {
        lock.lock();
        try {
            action.run();
        } finally {
            lock.unlock();
        }
    }

    public void lock() {
        lock.lock();
    }

    public void unlock() {
        lock.unlock();
    }
}
