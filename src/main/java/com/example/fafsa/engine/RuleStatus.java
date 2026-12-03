package com.example.fafsa.engine;

/** Outcome of one rule for one application. */
public enum RuleStatus {
  PASSED,
  FAILED,
  /** The rule's {@link EditRule#appliesTo} guard was false, so it was not evaluated. */
  SKIPPED
}
