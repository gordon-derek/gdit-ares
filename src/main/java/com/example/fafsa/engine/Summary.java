package com.example.fafsa.engine;

import java.util.List;

/** Counts derived from the per-rule results; {@code errors + warnings == failed}. */
public record Summary(int passed, int failed, int skipped, int errors, int warnings) {

  public static Summary from(List<RuleResult> results) {
    return new Summary(
        count(results, RuleStatus.PASSED),
        count(results, RuleStatus.FAILED),
        count(results, RuleStatus.SKIPPED),
        (int) results.stream().filter(r -> r.failedWith(Severity.ERROR)).count(),
        (int) results.stream().filter(r -> r.failedWith(Severity.WARNING)).count());
  }

  private static int count(List<RuleResult> results, RuleStatus status) {
    return (int) results.stream().filter(r -> r.status() == status).count();
  }
}
