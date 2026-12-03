package com.example.fafsa.engine;

/** Verdict for the whole application. */
public enum OverallStatus {
  /** No rule failed. */
  VALID,
  /** Only WARNING rules failed: processable, but worth a review. */
  VALID_WITH_WARNINGS,
  /** At least one ERROR rule failed: must be corrected. */
  INVALID;

  static OverallStatus from(Summary summary) {
    if (summary.errors() > 0) {
      return INVALID;
    }
    return summary.warnings() > 0 ? VALID_WITH_WARNINGS : VALID;
  }
}
