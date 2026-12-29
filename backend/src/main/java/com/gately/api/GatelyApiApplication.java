package com.gately.api;

import com.gately.api.config.CorsProperties;
import com.gately.api.config.JwtProperties;
import com.gately.api.config.MailProperties;
import com.gately.api.config.RateLimitProperties;
import com.gately.api.config.SecurityProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({
        JwtProperties.class,
        CorsProperties.class,
        MailProperties.class,
        SecurityProperties.class,
        RateLimitProperties.class
})
public class GatelyApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatelyApiApplication.class, args);
    }
}