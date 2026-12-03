package com.example.fafsa.rules;

import com.example.fafsa.engine.EditRule;
import com.example.fafsa.engine.Severity;
import com.example.fafsa.engine.Violation;
import com.example.fafsa.model.ApplicationData;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * FAFSA-005: the number in college cannot exceed the number in household. Applies only when both
 * counts are present; missing counts are not flagged by this rule.
 */
@Component
public class HouseholdRule implements EditRule {

  @Override
  public String id() {
    return "FAFSA-005";
  }

  @Override
  public String description() {
    return "Number in college cannot exceed number in household";
  }

  @Override
  public Severity severity() {
    return Severity.ERROR;
  }

  @Override
  public boolean appliesTo(ApplicationData app) {
    return app != null
        && app.household() != null
        && app.household().numberInHousehold() != null
        && app.household().numberInCollege() != null;
  }

  @Override
  public Optional<Violation> evaluate(ApplicationData app) {
    if (!appliesTo(app)) {
      return Optional.empty();
    }
    int inHousehold = app.household().numberInHousehold();
    int inCollege = app.household().numberInCollege();
    if (inCollege > inHousehold) {
      return Optional.of(
          new Violation(
              "household.numberInCollege",
              "Number in college ("
                  + inCollege
                  + ") exceeds number in household ("
                  + inHousehold
                  + ").",
              "Number in college must not be more than number in household, which includes the"
                  + " student."));
    }
    return Optional.empty();
  }
}
