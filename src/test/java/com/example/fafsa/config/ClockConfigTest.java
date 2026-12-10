package com.example.fafsa.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** "Today" comes from the configured zone, not the server's, so every server agrees on ages. */
@SpringBootTest
class ClockConfigTest {

  @Autowired private Clock clock;

  @Test
  void clockUsesTheConfiguredZoneNotTheServers() {
    assertThat(clock.getZone()).isEqualTo(ZoneId.of("America/New_York"));
  }
}
