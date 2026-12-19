package conf.fsync;

import java.io.BufferedWriter;
import java.io.IOException;
import java.util.List;

/**
 * Writes and flushes every request immediately.
 *
 * <p>Safest policy - no data loss on crash, but highest disk I/O.
 */
public class AlwaysFsyncStrategy implements FsyncStrategy {

    @Override
    public void onRequest(String request, BufferedWriter writer, List<String> buffer)
            throws IOException {
        writer.write(request);
        writer.newLine();
        writer.flush();
    }

    @Override
    public boolean requiresPeriodicFlush() {
        return false;
    }
}
