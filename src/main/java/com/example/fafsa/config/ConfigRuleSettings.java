package com.example.fafsa.config;

import com.example.fafsa.engine.EditRule;
import com.example.fafsa.engine.RuleSettings;
import com.example.fafsa.engine.Severity;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Rule settings from {@link RuleProperties}: a rule can be switched off or have its severity
 * changed by configuration, without a code change or redeploying new code. Rule ids are matched
 * case-insensitively, since property binding may lower-case map keys.
 */
@Component
public class ConfigRuleSettings implements RuleSettings {

  private final String version;
  private final Map<String, RuleProperties.Override> overrides;

  public ConfigRuleSettings(RuleProperties properties) {
    this.version = properties.version();
    this.overrides =
        properties.overrides().entrySet().stream()
            .collect(Collectors.toUnmodifiableMap(e -> normalize(e.getKey()), Map.Entry::getValue));
  }

  @Override
  public boolean isEnabled(String ruleId) {
    RuleProperties.Override o = overrides.get(normalize(ruleId));
    return o == null || o.enabled() == null || o.enabled();
  }

  @Override
  public Severity severityFor(EditRule rule) {
    RuleProperties.Override o = overrides.get(normalize(rule.id()));
    return o == null || o.severity() == null ? rule.severity() : o.severity();
  }

  @Override
  public String ruleSetVersion() {
    return version;
  }

  @Override
  public Set<String> configuredRuleIds() {
    return overrides.keySet();
  }

  private static String normalize(String ruleId) {
    return ruleId.toUpperCase(Locale.ROOT);
  }
}
