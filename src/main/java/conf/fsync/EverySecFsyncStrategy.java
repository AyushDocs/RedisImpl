package conf.fsync;

import java.io.BufferedWriter;
import java.io.IOException;
import java.util.List;

/**
 * Buffers requests in memory and flushes them to disk every second.
 *
 * <p>Balance between performance and safety - up to 1 second of data may be
 * lost on crash.
 */
public class EverySecFsyncStrategy implements FsyncStrategy {

    @Override
    public void onRequest(String request, BufferedWriter writer, List<String> buffer)
            throws IOException {
        buffer.add(request);
    }

    @Override
    public boolean requiresPeriodicFlush() {
        return true;
    }
}
