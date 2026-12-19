package conf.fsync;

import java.io.BufferedWriter;
import java.io.IOException;
import java.util.List;

/**
 * Never writes to disk.
 *
 * <p>Best performance, but all AOF data is lost on crash.
 */
public class NoFsyncStrategy implements FsyncStrategy {

    @Override
    public void onRequest(String request, BufferedWriter writer, List<String> buffer)
            throws IOException {
        // No-op: data may be lost on crash
    }

    @Override
    public boolean requiresPeriodicFlush() {
        return false;
    }
}
