package com.example.fafsa.engine;

import com.example.fafsa.model.ApplicationData;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.stereotype.Component;

/**
 * Applies every enabled rule to an application and collects all results. There is no
 * short-circuiting, so one response lists everything that needs fixing. Rules are independent of
 * each other and run in id order, which keeps output stable. The engine holds no per-request state,
 * so one instance serves concurrent requests.
 */
@Component
public class RuleEngine {

  private final List<EditRule> rules;
  private final RuleSettings settings;

  public RuleEngine(List<EditRule> rules, RuleSettings settings) {
    this.rules = rules.stream().sorted(Comparator.comparing(EditRule::id)).toList();
    this.settings = settings;
    Set<String> ids = new HashSet<>();
    for (EditRule rule : this.rules) {
      if (!ids.add(rule.id())) {
        throw new IllegalStateException("Duplicate edit rule id: " + rule.id());
      }
    }
    Set<String> unknown = new TreeSet<>(settings.configuredRuleIds());
    unknown.removeAll(ids);
    if (!unknown.isEmpty()) {
      throw new IllegalStateException("Configuration names unknown edit rule ids: " + unknown);
    }
  }

  /** All registered rules in id order, enabled or not. */
  public List<EditRule> rules() {
    return rules;
  }

  public ValidationResult validate(ApplicationData app, String requestId) {
    Objects.requireNonNull(app, "app");
    List<RuleResult> results = new ArrayList<>(rules.size());
    for (EditRule rule : rules) {
      if (settings.isEnabled(rule.id())) {
        results.add(apply(rule, settings.severityFor(rule), app));
      }
    }
    Summary summary = Summary.from(results);
    return new ValidationResult(
        requestId,
        settings.ruleSetVersion(),
        OverallStatus.from(summary),
        summary,
        List.copyOf(results));
  }

  private static RuleResult apply(EditRule rule, Severity severity, ApplicationData app) {
    if (!rule.appliesTo(app)) {
      return RuleResult.skipped(rule, severity);
    }
    return rule.evaluate(app)
        .map(violation -> RuleResult.failed(rule, severity, violation))
        .orElseGet(() -> RuleResult.passed(rule, severity));
  }
}
