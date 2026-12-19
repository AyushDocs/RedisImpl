package conf.fsync;

import java.io.BufferedWriter;
import java.io.IOException;
import java.util.List;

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
