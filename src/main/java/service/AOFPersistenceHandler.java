package service;

import conf.ConfigurationConstants;
import conf.ConfigurationManager;
import conf.fsync.FsyncStrategy;
import requests.Request;
import requests.model.Client;
import requests.model.Command;
import util.RequestParser;
import util.RespSerializer;

import java.io.*;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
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
            this.writer = Files.newBufferedWriter(aofPath, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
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

    /** Appends one command in raw RESP framing, so values may contain spaces. */
    public synchronized void appendRequest(List<String> requestParts) {
        appendRequest(RespSerializer.asArray(requestParts));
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
            }
            writer.flush();
        } catch (IOException e) {
            log.error("AOF write failed", e);
        }

        buffer.clear();
    }

    public boolean loadFromAof() throws IOException {
        Path path = Path.of(ConfigurationConstants.AOF_FILE_PATH);
        if (!Files.exists(path) || Files.size(path) == 0) return false;

        byte[] bytes = Files.readAllBytes(path);
        Client dummy = new Client(null);

        int first = 0;
        while (first < bytes.length && (bytes[first] == '\r' || bytes[first] == '\n'
                || bytes[first] == ' ' || bytes[first] == '\t')) {
            first++;
        }
        if (first >= bytes.length) {
            return false;
        }
        // New files are a stream of RESP arrays. Legacy space-delimited files
        // (written before RESP framing) are still replayed for compatibility.
        return bytes[first] == '*' ? loadRespAof(bytes, dummy) : loadLegacyAof(path, dummy);
    }

    private boolean loadRespAof(byte[] bytes, Client dummy) throws IOException {
        ByteBuffer buffer = ByteBuffer.wrap(bytes);
        boolean loaded = false;
        int commandNumber = 0;

        while (buffer.position() < buffer.limit()) {
            int start = buffer.position();
            byte next = bytes[start];
            if (next == '\r' || next == '\n' || next == ' ' || next == '\t') {
                buffer.position(start + 1);
                continue;
            }
            commandNumber++;
            Request request;
            try {
                if (next == '*') {
                    request = RequestParser.parseAOFRequest(buffer);
                } else {
                    // Legacy space-delimited line (files written before RESP framing).
                    int end = start;
                    while (end < bytes.length && bytes[end] != '\n') {
                        end++;
                    }
                    String line = new String(bytes, start, end - start, StandardCharsets.UTF_8).strip();
                    buffer.position(end);
                    request = RequestParser.parseAOFRequests(line);
                }
            } catch (BufferUnderflowException e) {
                throw new IOException("Truncated AOF command " + commandNumber
                        + " at byte offset " + start, e);
            } catch (IOException | RuntimeException e) {
                throw new IOException("Invalid AOF command " + commandNumber
                        + " at byte offset " + start, e);
            }
            if (Command.INVALID.equals(request.getCommand())) {
                throw new IOException("Invalid AOF command " + commandNumber
                        + " at byte offset " + start);
            }
            try {
                request.execute(dummy);
            } catch (RuntimeException e) {
                throw new IOException("Failed to apply AOF command " + commandNumber
                        + " at byte offset " + start, e);
            }
            loaded = true;
        }
        return loaded;
    }

    private boolean loadLegacyAof(Path path, Client dummy) throws IOException {
        boolean loaded = false;

        try (BufferedReader br = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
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
