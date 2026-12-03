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
 * FAFSA-001: the student must be at least 14. Age is counted in full years, so the student turns 14
 * on the 14th birthday itself; a date of birth in the future is reported separately from "too
 * young".
 */
@Component
public class StudentAgeRule implements EditRule {

  static final int MINIMUM_AGE = 14;
  private static final String FIELD = "studentInfo.dateOfBirth";

  private final Clock clock;

  public StudentAgeRule(Clock clock) {
    this.clock = clock;
  }

  @Override
  public String id() {
    return "FAFSA-001";
  }

  @Override
  public String description() {
    return "Student must be at least 14 years old";
  }

  @Override
  public Severity severity() {
    return Severity.ERROR;
  }

  @Override
  public Optional<Violation> evaluate(ApplicationData app) {
    if (app == null || app.studentInfo() == null || app.studentInfo().dateOfBirth() == null) {
      return Optional.of(
          new Violation(
              FIELD,
              "Date of birth is required.",
              "Enter the student's date of birth as YYYY-MM-DD."));
    }
    LocalDate dateOfBirth = app.studentInfo().dateOfBirth();
    LocalDate today = LocalDate.now(clock);
    if (dateOfBirth.isAfter(today)) {
      return Optional.of(
          new Violation(
              FIELD,
              "Date of birth is in the future.",
              "Check the date of birth; it cannot be later than today."));
    }
    int age = Period.between(dateOfBirth, today).getYears();
    if (age < MINIMUM_AGE) {
      return Optional.of(
          new Violation(
              FIELD,
              "Student is " + age + " years old; the minimum age is " + MINIMUM_AGE + ".",
              "Check the date of birth; the student must be at least "
                  + MINIMUM_AGE
                  + " years old."));
    }
    return Optional.empty();
  }
}
