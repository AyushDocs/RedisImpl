package conf.fsync;

import java.io.BufferedWriter;
import java.io.IOException;
import java.util.List;

/**
 * Strategy for persisting AOF (Append Only File) requests.
 *
 * <p>Defines how a request is persisted based on the chosen fsync policy,
 * encapsulating the write decision so that {@link service.AOFPersistenceHandler}
 * does not need conditional logic for each policy.
 */
public interface FsyncStrategy {

    /**
     * Persist a single request according to this strategy.
     *
     * @param writer  the AOF output writer
     * @param request the request string to persist
     * @param buffer  the in-memory buffer used by periodic-flush strategies
     * @throws IOException if the write operation fails
     */
    void onRequest(String request, BufferedWriter writer, List<String> buffer) throws IOException;

    /**
     * Whether this strategy requires a background periodic flush task.
     *
     * @return true if a scheduled flush should be started
     */
    boolean requiresPeriodicFlush();
}
