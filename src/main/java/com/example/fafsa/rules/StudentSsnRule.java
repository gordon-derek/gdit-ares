package com.example.fafsa.rules;

import com.example.fafsa.engine.EditRule;
import com.example.fafsa.engine.Severity;
import com.example.fafsa.engine.Violation;
import com.example.fafsa.model.ApplicationData;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Checks the student SSN is present and well-formed; messages never echo the SSN (PII). */
@Component
public class StudentSsnRule implements EditRule {

  private static final String FIELD = "studentInfo.ssn";
  private static final String HOW_TO_FIX =
      "Enter the student's 9-digit SSN without dashes or spaces, e.g. 123456789.";

  @Override
  public String id() {
    return "FAFSA-002";
  }

  @Override
  public String description() {
    return "Student SSN must be exactly 9 digits";
  }

  @Override
  public Severity severity() {
    return Severity.ERROR;
  }

  @Override
  public Optional<Violation> evaluate(ApplicationData app) {
    String ssn = ssnOf(app);
    if (ssn == null || ssn.isBlank()) {
      return Optional.of(violation("Student SSN is required."));
    }
    if (!SsnFormat.isValid(ssn)) {
      return Optional.of(violation("Student SSN must be exactly 9 digits."));
    }
    return Optional.empty();
  }

  private static String ssnOf(ApplicationData app) {
    return app == null || app.studentInfo() == null ? null : app.studentInfo().ssn();
  }

  private static Violation violation(String message) {
    return new Violation(FIELD, message, HOW_TO_FIX);
  }
}
