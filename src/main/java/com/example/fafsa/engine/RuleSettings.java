package com.example.fafsa.engine;

import java.util.Set;

/**
 * Per-deployment rule configuration: which rules run, at what severity, under which version label.
 * The engine only asks this interface, so where settings come from can change without touching it.
 */
public interface RuleSettings {

  boolean isEnabled(String ruleId);

  Severity severityFor(EditRule rule);

  /** Label of the active rule set, echoed in every response so results are traceable. */
  String ruleSetVersion();

  /**
   * Rule ids these settings mention. The engine fails startup if any is not a registered rule, so a
   * typo in configuration cannot silently do nothing.
   */
  default Set<String> configuredRuleIds() {
    return Set.of();
  }
}
