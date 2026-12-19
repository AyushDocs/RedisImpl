package util;

import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
public class RedisThreadFactory implements ThreadFactory {

    private final String threadNamePrefix;
    private final boolean daemon;
    private final AtomicInteger threadCount = new AtomicInteger(1);

    public RedisThreadFactory(String threadNamePrefix) {
        this(threadNamePrefix, true);
    }

    public RedisThreadFactory(String threadNamePrefix, boolean daemon) {
        this.threadNamePrefix = threadNamePrefix;
        this.daemon = daemon;
    }

    @Override
    public Thread newThread(Runnable runnable) {
        Thread thread = new Thread(runnable, threadNamePrefix + "-" + threadCount.getAndIncrement());
        thread.setDaemon(daemon);
        thread.setUncaughtExceptionHandler((t, throwable) ->
                log.error("Uncaught exception in thread '{}'", t.getName(), throwable));
        return thread;
    }
}
