package com.example.fafsa.rules;

import com.example.fafsa.engine.EditRule;
import com.example.fafsa.engine.Severity;
import com.example.fafsa.engine.Violation;
import com.example.fafsa.model.ApplicationData;
import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * FAFSA-009: warns when the student would be over 120. Skipped for a missing or future date of
 * birth, which FAFSA-001 already reports, so the same problem is not flagged twice.
 */
@Component
public class AgePlausibilityRule implements EditRule {

  static final int MAXIMUM_AGE = 120;

  private final Clock clock;

  public AgePlausibilityRule(Clock clock) {
    this.clock = clock;
  }

  @Override
  public String id() {
    return "FAFSA-009";
  }

  @Override
  public String description() {
    return "Student age should not exceed 120 years";
  }

  @Override
  public Severity severity() {
    return Severity.WARNING;
  }

  @Override
  public boolean appliesTo(ApplicationData app) {
    if (app == null || app.studentInfo() == null || app.studentInfo().dateOfBirth() == null) {
      return false;
    }
    return !app.studentInfo().dateOfBirth().isAfter(LocalDate.now(clock));
  }

  @Override
  public Optional<Violation> evaluate(ApplicationData app) {
    if (!appliesTo(app)) {
      return Optional.empty();
    }
    int age = Period.between(app.studentInfo().dateOfBirth(), LocalDate.now(clock)).getYears();
    if (age > MAXIMUM_AGE) {
      return Optional.of(
          new Violation(
              "studentInfo.dateOfBirth",
              "Student would be " + age + " years old, which is unlikely.",
              "Check the year of birth for a typo."));
    }
    return Optional.empty();
  }
}
