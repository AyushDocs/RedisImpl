package service;

import conf.ConfigurationConstants;
import conf.ConfigurationManager;
import conf.fsync.FsyncStrategy;
import requests.Request;
import requests.model.Client;
import requests.model.Command;
import util.RequestParser;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import lombok.extern.slf4j.Slf4j;
import util.RedisThreadFactory;

@Slf4j
public class AOFPersistenceHandler {

    private static AOFPersistenceHandler instance;

    private FsyncStrategy fsyncStrategy;
    private ScheduledExecutorService executorService;

    private BufferedWriter writer;
    private List<String> buffer;
    private boolean closed;

    public static AOFPersistenceHandler getInstance() {
        if (instance == null) {
            instance = new AOFPersistenceHandler();
        }

        return instance;
    }

    private AOFPersistenceHandler() {
        try {
            Path aofPath = Path.of(ConfigurationConstants.AOF_FILE_PATH);
            Files.createDirectories(aofPath.toAbsolutePath().getParent());
            this.writer = new BufferedWriter(new FileWriter(aofPath.toFile(), true));
            this.fsyncStrategy = ConfigurationManager.getInstance().getConfiguration().getFsyncStrategy();
            this.buffer = new LinkedList<>();

            if (fsyncStrategy.requiresPeriodicFlush()) {
                this.executorService = Executors.newScheduledThreadPool(1, new RedisThreadFactory("redis-aof-persistence"));
                this.executorService.scheduleAtFixedRate(this::flushToDisk, 1, 1, TimeUnit.SECONDS);
            }
        } catch (IOException e) {
            log.error("Append only file persistence setup failed", e);
        }
    }

    public synchronized void appendRequest(String request) {
        if (closed) {
            return;
        }
        try {
            fsyncStrategy.onRequest(request, writer, buffer);
        } catch (IOException e) {
            log.error("AOF write failed", e);
        }
    }

    public synchronized void flush() {
        if (closed) {
            return;
        }
        flushToDisk();
        try {
            writer.flush();
        } catch (IOException e) {
            log.error("AOF flush failed", e);
        }
    }

    private synchronized void flushToDisk() {
        if (closed || buffer.isEmpty()) return;

        try {
            for (String request : buffer) {
                writer.write(request);
                writer.newLine();
            }
            writer.flush();
        } catch (IOException e) {
            log.error("AOF write failed", e);
        }

        buffer.clear();
    }

    public boolean loadFromAof() throws IOException {
        File file = new File(ConfigurationConstants.AOF_FILE_PATH);
        if (!file.exists() || file.length() == 0) return false;

        Client dummy = new Client(null);
        boolean loaded = false;

        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            int lineNumber = 0;
            while ((line = br.readLine()) != null) {
                lineNumber++;
                if (line.isBlank()) {
                    continue;
                }
                Request request;
                try {
                    request = RequestParser.parseAOFRequests(line);
                } catch (RuntimeException e) {
                    throw new IOException("Invalid AOF line " + lineNumber, e);
                }
                if (Command.INVALID.equals(request.getCommand())) {
                    throw new IOException("Invalid AOF line " + lineNumber);
                }
                try {
                    request.execute(dummy);
                } catch (RuntimeException e) {
                    throw new IOException("Failed to apply AOF line " + lineNumber, e);
                }
                loaded = true;
            }
        }
        return loaded;
    }

    public void shutdown() {
        flush();
        if (executorService != null) {
            executorService.shutdown();
        }
        synchronized (this) {
            if (closed) {
                return;
            }
            closed = true;
            try {
                writer.close();
            } catch (IOException e) {
                log.error("AOF close failed", e);
            }
        }
    }
}
