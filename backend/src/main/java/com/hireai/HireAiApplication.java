package com.hireai;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.TimeZone;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@EnableAsync
@EnableScheduling
@ConfigurationPropertiesScan
public class HireAiApplication {
    public static void main(String[] args) {
        // Store and exchange all timestamps in UTC. This also stops the PostgreSQL driver from sending
        // legacy zone names (e.g. "Asia/Calcutta" on Indian Windows machines) that PostgreSQL rejects.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(HireAiApplication.class, args);
    }
}
