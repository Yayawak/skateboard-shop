package com.skateshop.common.time;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class TimeConfig {

    /** Inject this everywhere instead of calling Instant.now() so tests can move time. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
