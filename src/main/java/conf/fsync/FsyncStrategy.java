package conf.fsync;

import java.io.BufferedWriter;
import java.io.IOException;
import java.util.List;

public interface FsyncStrategy {

    void onRequest(String request, BufferedWriter writer, List<String> buffer) throws IOException;

    boolean requiresPeriodicFlush();
}
