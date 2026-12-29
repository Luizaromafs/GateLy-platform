package com.gately.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.security")
public record SecurityProperties(int bcryptStrength, boolean openApiEnabled) {

    public SecurityProperties {
        if (bcryptStrength < 10 || bcryptStrength > 15) {
            bcryptStrength = 12;
        }
    }

    public static SecurityProperties defaults() {
        return new SecurityProperties(12, true);
    }
}
