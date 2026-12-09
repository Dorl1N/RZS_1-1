package com.ua.boardgames.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Годинник як залежність: сервіс відгуків бере час звідси, а не з {@code Instant.now()},
 * тож тест може підставити фіксований годинник.
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
