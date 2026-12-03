package com.example.fafsa.engine;

/**
 * Result of one rule. {@code severity} is the effective severity (after configuration); {@code
 * violation} is null unless {@code status} is FAILED.
 */
public record RuleResult(
    String ruleId, String description, Severity severity, RuleStatus status, Violation violation) {

  static RuleResult passed(EditRule rule, Severity severity) {
    return new RuleResult(rule.id(), rule.description(), severity, RuleStatus.PASSED, null);
  }

  static RuleResult skipped(EditRule rule, Severity severity) {
    return new RuleResult(rule.id(), rule.description(), severity, RuleStatus.SKIPPED, null);
  }

  static RuleResult failed(EditRule rule, Severity severity, Violation violation) {
    return new RuleResult(rule.id(), rule.description(), severity, RuleStatus.FAILED, violation);
  }

  boolean failedWith(Severity s) {
    return status == RuleStatus.FAILED && severity == s;
  }
}
