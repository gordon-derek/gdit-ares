package com.example.fafsa.config;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.fafsa.FafsaApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;

class UnknownRuleOverrideTest {

  @Test
  void typoInRuleOverrideStopsStartup() {
    SpringApplication app = new SpringApplication(FafsaApplication.class);
    app.setWebApplicationType(WebApplicationType.NONE);

    assertThatThrownBy(() -> app.run("--fafsa.rules.overrides[FAFSA-099].enabled=false").close())
        .rootCause()
        .hasMessageContaining("FAFSA-099");
  }
}
