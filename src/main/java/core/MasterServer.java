package core;

import conf.Configuration;
import conf.ConfigurationConstants;
import repository.RepositoryManager;
import service.AOFPersistenceHandler;
import service.BlockingOpsManager;
import service.EventLoop;
import service.MasterReplicationHandler;
import service.RdbPersistenceHandler;

import java.io.IOException;
import java.nio.file.Path;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class MasterServer extends Server {
    public MasterServer(Configuration conf) {
        super(conf);
    }

    @Override
    public void run() {
        boolean persistenceReady = false;
        try {
            AOFPersistenceHandler aof = AOFPersistenceHandler.getInstance();
            if (RdbPersistenceHandler.isNewerThan(Path.of(ConfigurationConstants.AOF_FILE_PATH))) {
                RdbPersistenceHandler.loadIfPresent(RepositoryManager.getInstance());
            } else if (!aof.loadFromAof()) {
                RdbPersistenceHandler.loadIfPresent(RepositoryManager.getInstance());
            }
            persistenceReady = true;
            // SIGTERM (docker stop) never unwinds run(), so save RDB from a shutdown hook.
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try {
                    RdbPersistenceHandler.save(RepositoryManager.getInstance());
                } catch (IOException e) {
                    log.error("RDB persistence failed during shutdown.", e);
                }
            }, "redis-rdb-shutdown"));
            EventLoop.getInstance().start();
        } catch (IOException e) {
            log.error("Exception while running redis master server.", e);
        } finally {
            if (persistenceReady) {
                try {
                    RdbPersistenceHandler.save(RepositoryManager.getInstance());
                } catch (IOException e) {
                    log.error("RDB persistence failed during shutdown.", e);
                }
            }
            AOFPersistenceHandler.getInstance().shutdown();
            BlockingOpsManager.getInstance().shutdown();
            MasterReplicationHandler.getInstance().shutdown();
        }
    }
}
