package service;

import conf.ConfigurationConstants;
import conf.ConfigurationManager;
import conf.fsync.FsyncStrategy;
import requests.Request;
import requests.model.Client;
import util.RequestParser;

import java.io.*;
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

    public static AOFPersistenceHandler getInstance() {
        if (instance == null) {
            instance = new AOFPersistenceHandler();
        }

        return instance;
    }

    private AOFPersistenceHandler() {
        try {
            this.writer = new BufferedWriter(new FileWriter(ConfigurationConstants.AOF_FILE_PATH, true));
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

    public void appendRequest(String request) {
        try {
            fsyncStrategy.onRequest(request, writer, buffer);
        } catch (IOException e) {
            log.error("AOF write failed", e);
        }
    }

    private void flushToDisk() {
        if (buffer.isEmpty()) return;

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

    public void loadFromAof() {
        File file = new File(ConfigurationConstants.AOF_FILE_PATH);
        if (!file.exists()) return;

        Client dummy = new Client(null);

        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                Request request = RequestParser.parseAOFRequests(line);
                request.execute(dummy);
            }

        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public void shutdown() {
        if (executorService != null) {
            executorService.shutdown();
        }
    }
}
