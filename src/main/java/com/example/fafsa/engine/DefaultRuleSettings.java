package com.example.fafsa.engine;

import org.springframework.stereotype.Component;

/** Every rule enabled at its own severity. */
@Component
public class DefaultRuleSettings implements RuleSettings {

  static final String RULE_SET_VERSION = "2027-28.1";

  @Override
  public boolean isEnabled(String ruleId) {
    return true;
  }

  @Override
  public Severity severityFor(EditRule rule) {
    return rule.severity();
  }

  @Override
  public String ruleSetVersion() {
    return RULE_SET_VERSION;
  }
}
