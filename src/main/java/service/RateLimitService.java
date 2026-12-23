package service;

import requests.model.Client;

import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

public class RateLimitService {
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

    private final int maxRequests;
    private final long windowNanos;
    private final LongSupplier ticker;

    public RateLimitService() {
        this(DEFAULT_MAX_REQUESTS, DEFAULT_WINDOW_NANOS, System::nanoTime);
    }

    public RateLimitService(int maxRequests, long windowNanos, LongSupplier ticker) {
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
}
