package conf.fsync;

import java.io.BufferedWriter;
import java.io.IOException;
import java.util.List;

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
