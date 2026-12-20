package requests.chain;

import lombok.extern.slf4j.Slf4j;
import requests.Request;
import requests.model.Client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/**
 * Enforces a fixed-window request limit independently for each client.
 */
@Slf4j
public class RateLimitHandler extends AbstractRequestHandler {
    /** Requests per window per client; 0 (default) disables rate limiting. */
    public static final String RATE_LIMIT_ENV = "REDIS_RATE_LIMIT_MAX_REQUESTS";
    public static final int DEFAULT_MAX_REQUESTS = configuredMaxRequests();
    public static final long DEFAULT_WINDOW_NANOS = TimeUnit.SECONDS.toNanos(1);

    private static int configuredMaxRequests() {
        String value = System.getenv(RATE_LIMIT_ENV);
        if (value == null || value.isBlank()) {
            return 0;
        }
        try {
            return Math.max(0, Integer.parseInt(value.trim()));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
    public static final String RATE_LIMIT_ERROR = "-ERR rate limit exceeded\r\n";

    private final int maxRequests;
    private final long windowNanos;
    private final LongSupplier ticker;

    public RateLimitHandler() {
        this(DEFAULT_MAX_REQUESTS, DEFAULT_WINDOW_NANOS, System::nanoTime);
    }

    public RateLimitHandler(int maxRequests, long windowNanos, LongSupplier ticker) {
        if (maxRequests < 0 || windowNanos <= 0) {
            throw new IllegalArgumentException("Rate limit must be >= 0 and window must be positive");
        }
        this.maxRequests = maxRequests;
        this.windowNanos = windowNanos;
        this.ticker = ticker;
    }

    public boolean admit(Client client) {
        if (maxRequests == 0) {
            return true; // rate limiting disabled
        }
        return client.allowRequest(ticker.getAsLong(), maxRequests, windowNanos);
    }

    @Override
    public boolean handle(Request request, Client client) throws IOException {
        if (!admit(client)) {
            log.debug("Rate limit exceeded for command: {}", request.getCommand());
            client.write(RATE_LIMIT_ERROR.getBytes(StandardCharsets.UTF_8));
            return true;
        }
        return passToNext(request, client);
    }
}
