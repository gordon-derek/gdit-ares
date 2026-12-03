package com.example.fafsa.config;

import com.example.fafsa.engine.Severity;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code fafsa.rules.*} from application.yml (or env vars / a mounted config file in a deployment).
 *
 * @param version rule-set label echoed in every response
 * @param overrides per rule id; any field left out keeps the rule's default
 */
@ConfigurationProperties("fafsa.rules")
public record RuleProperties(
    @DefaultValue("unversioned") String version, Map<String, Override> overrides) {

  public RuleProperties {
    overrides = overrides == null ? Map.of() : Map.copyOf(overrides);
  }

  /**
   * @param enabled {@code false} stops the rule running (it is left out of results)
   * @param severity replaces the rule's own severity
   */
  public record Override(Boolean enabled, Severity severity) {}
}
