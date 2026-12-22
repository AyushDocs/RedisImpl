package requests;

import requests.model.Client;
import requests.model.Command;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public class MetricsRequestDecorator extends RequestDecorator {

    private static final Map<Command, AtomicLong> commandCounts = new ConcurrentHashMap<>();

    public MetricsRequestDecorator(Request delegate) {
        super(delegate);
    }

    @Override
    public void execute(Client client) throws IOException {
        Command command = delegate.getCommand();
        commandCounts.computeIfAbsent(command, k -> new AtomicLong()).incrementAndGet();
        delegate.execute(client);
    }

    public static long getCount(Command command) {
        AtomicLong count = commandCounts.get(command);
        return count == null ? 0 : count.get();
    }

    public static Map<Command, Long> getAllCounts() {
        Map<Command, Long> result = new ConcurrentHashMap<>();
        commandCounts.forEach((cmd, cnt) -> result.put(cmd, cnt.get()));
        return result;
    }

    public static void resetCounts() {
        commandCounts.clear();
    }
}
