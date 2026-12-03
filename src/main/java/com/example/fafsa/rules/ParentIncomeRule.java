package com.example.fafsa.rules;

import com.example.fafsa.engine.EditRule;
import com.example.fafsa.engine.Severity;
import com.example.fafsa.engine.Violation;
import com.example.fafsa.model.ApplicationData;
import com.example.fafsa.model.DependencyStatus;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Dependent students must report parent income. Only presence is checked: zero and negative amounts
 * pass here, since negative values are FAFSA-004's concern. Skipped unless the student is
 * dependent.
 */
@Component
public class ParentIncomeRule implements EditRule {

  @Override
  public String id() {
    return "FAFSA-003";
  }

  @Override
  public String description() {
    return "Dependent students must report parent income";
  }

  @Override
  public Severity severity() {
    return Severity.ERROR;
  }

  @Override
  public boolean appliesTo(ApplicationData app) {
    return app.dependencyStatus() == DependencyStatus.DEPENDENT;
  }

  @Override
  public Optional<Violation> evaluate(ApplicationData app) {
    if (app.income() != null && app.income().parentIncome() != null) {
      return Optional.empty();
    }
    return Optional.of(
        new Violation(
            "income.parentIncome",
            "Parent income is required for a dependent student.",
            "Enter parent income (0 if none), or check the dependency status."));
  }
}
