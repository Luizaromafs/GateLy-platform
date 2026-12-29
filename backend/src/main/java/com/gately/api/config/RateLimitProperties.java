package com.gately.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.rate-limit")
public record RateLimitProperties(
        boolean enabled,
        boolean trustProxyHeaders,
        int authMaxRequests,
        int authWindowSeconds,
        int checkInMaxRequests,
        int checkInWindowSeconds,
        int maxTrackedClients
) {

    public RateLimitProperties {
        if (authMaxRequests <= 0) {
            authMaxRequests = 20;
        }
        if (authWindowSeconds <= 0) {
            authWindowSeconds = 60;
        }
        if (checkInMaxRequests <= 0) {
            checkInMaxRequests = 120;
        }
        if (checkInWindowSeconds <= 0) {
            checkInWindowSeconds = 60;
        }
        if (maxTrackedClients <= 0) {
            maxTrackedClients = 10_000;
        }
    }

    public static RateLimitProperties defaults() {
        return new RateLimitProperties(true, false, 20, 60, 120, 60, 10_000);
    }
}
