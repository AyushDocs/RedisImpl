package service;

import conf.ConfigurationManager;
import conf.MasterConfiguration;
import core.Replica;
import requests.model.Client;
import requests.model.Command;
import util.RedisThreadFactory;
import util.RespSerializer;
import util.ResponseParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class MasterReplicationHandler extends Thread {
    private static MasterReplicationHandler instance;

    private static final List<String> REPLCONF_GETACK = List.of("REPLCONF", "GETACK", "*");
    private static final String ACK = "ACK";

    private volatile boolean isRunning;
    private final ExecutorService executorService;
    private final MasterConfiguration configuration;

    public static MasterReplicationHandler getInstance() {
        if (instance == null) {
            instance = new MasterReplicationHandler();
            instance.setDaemon(true);
        }

        return instance;
    }

    private MasterReplicationHandler() {
        this.configuration = (MasterConfiguration) ConfigurationManager.getInstance().getConfiguration();
        this.executorService = Executors.newSingleThreadExecutor(new RedisThreadFactory("redis-master-replication"));
    }

    @Override
    public void run() {
        isRunning = true;
        while (true) {
            for (Replica replica : configuration.getReplicas()) {
                CompletableFuture.runAsync(getAckTask(replica));
            }

            try {
                Thread.sleep(5000);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        }
    }

    public void propagateRequests(byte[] request) {
        // Snapshot the target set at submission time. A request committed before
        // PSYNC must not observe a replica registered by a later PSYNC.
        List<Replica> targets = List.copyOf(configuration.getReplicas());
        executorService.submit(() -> {
            for (Replica replica : targets) {
                try {
                    Client client = replica.getClient();
                    client.write(request);
                } catch (IOException e) {
                    log.debug("Exception propagating request to replica; removing replica.", e);
                    configuration.removeReplica(replica);
                    replica.getClient().closeConnection();
                }
            }
        });
    }

    public boolean isRunning() {
        return isRunning;
    }

    private static Runnable getAckTask(Replica replica) {
        return () -> {
            try {
                Client client = replica.getClient();
                client.write(RespSerializer.asArray(REPLCONF_GETACK).getBytes(StandardCharsets.UTF_8));

                List<String> items = ResponseParser.parseResponse(client);

                if (!Command.of("REPLCONF").getName().equalsIgnoreCase(items.get(0))
                        || !ACK.equalsIgnoreCase((items.get(1)))) {

                    throw new IOException("Expected REPLCONF response");
                }

                int bytesProcessed = Integer.parseInt(items.get(2));
                replica.setBytesProcessed(bytesProcessed);

                log.info("Replica {} bytes processed: {}", client, replica.getBytesProcessed());

            } catch (IOException e) {
                log.error("Exception propagating request to replica.", e);
            }
        };
    }

    public void shutdown() {
        executorService.shutdown();
    }
}
