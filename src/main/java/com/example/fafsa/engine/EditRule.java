package com.example.fafsa.engine;

import com.example.fafsa.model.ApplicationData;
import java.util.Optional;

/**
 * One FAFSA edit. Implementations are stateless Spring components; the engine discovers them, so
 * adding a rule means adding one class (and its test).
 *
 * <p>Both methods must tolerate any combination of missing (null) data and must not throw.
 */
public interface EditRule {

  /** Stable identifier, e.g. {@code FAFSA-001}. Results are reported in id order. */
  String id();

  /** One-line description of what the rule checks. */
  String description();

  /** Default severity; configuration may override it. */
  Severity severity();

  /** Guard for conditional rules. {@code false} means the rule is reported as SKIPPED. */
  default boolean appliesTo(ApplicationData app) {
    return true;
  }

  /** Empty when the application passes, otherwise what is wrong. Only called if it applies. */
  Optional<Violation> evaluate(ApplicationData app);
}
