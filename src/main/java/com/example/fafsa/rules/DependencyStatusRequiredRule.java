package com.example.fafsa.rules;

import com.example.fafsa.engine.EditRule;
import com.example.fafsa.engine.Severity;
import com.example.fafsa.engine.Violation;
import com.example.fafsa.model.ApplicationData;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Dependency status must be given. FAFSA-003 (parent income) only applies to dependent students, so
 * without this rule an application could leave the status out and skip the parent-income check.
 */
@Component
public class DependencyStatusRequiredRule implements EditRule {

  @Override
  public String id() {
    return "FAFSA-010";
  }

  @Override
  public String description() {
    return "Dependency status is required";
  }

  @Override
  public Severity severity() {
    return Severity.ERROR;
  }

  @Override
  public Optional<Violation> evaluate(ApplicationData app) {
    if (app.dependencyStatus() != null) {
      return Optional.empty();
    }
    return Optional.of(
        new Violation(
            "dependencyStatus",
            "Dependency status is required.",
            "Set dependency status to dependent or independent; it decides whether parent income"
                + " is required."));
  }
}
