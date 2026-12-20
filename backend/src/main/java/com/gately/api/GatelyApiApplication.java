package com.gately.api;

import com.gately.api.config.CorsProperties;
import com.gately.api.config.JwtProperties;
import com.gately.api.config.MailProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({JwtProperties.class, CorsProperties.class, MailProperties.class})
public class GatelyApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatelyApiApplication.class, args);
    }
}