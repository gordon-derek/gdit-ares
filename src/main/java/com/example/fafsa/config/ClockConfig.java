package com.example.fafsa.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The {@link Clock} that date-based rules use for "today". It is pinned to one configured time zone
 * ({@code fafsa.time-zone}, Eastern by default) rather than the server's, so a student who turns 14
 * today gets the same answer from every server, wherever it runs. Injected so tests can fix the
 * date.
 */
@Configuration
public class ClockConfig {

  @Bean
  Clock clock(@Value("${fafsa.time-zone:America/New_York}") String timeZone) {
    return Clock.system(ZoneId.of(timeZone));
  }
}
