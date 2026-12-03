package com.example.fafsa.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Provides the system {@link Clock}; injected so date-based rules are testable with a fixed clock.
 */
@Configuration
public class ClockConfig {

  @Bean
  Clock clock() {
    return Clock.systemDefaultZone();
  }
}
