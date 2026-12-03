package com.example.fafsa.rules;

import com.example.fafsa.engine.EditRule;
import com.example.fafsa.engine.Severity;
import com.example.fafsa.engine.Violation;
import com.example.fafsa.model.ApplicationData;
import com.example.fafsa.model.MaritalStatus;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * The spouse SSN should be exactly 9 digits (a WARNING). Skipped when the spouse SSN is missing,
 * because FAFSA-007 already reports that as an ERROR and it should not be reported twice. The
 * message never echoes the SSN.
 */
@Component
public class SpouseSsnRule implements EditRule {

  @Override
  public String id() {
    return "FAFSA-008";
  }

  @Override
  public String description() {
    return "Spouse SSN should be exactly 9 digits";
  }

  @Override
  public Severity severity() {
    return Severity.WARNING;
  }

  @Override
  public boolean appliesTo(ApplicationData app) {
    if (app.maritalStatus() != MaritalStatus.MARRIED || app.spouseInfo() == null) {
      return false;
    }
    String ssn = app.spouseInfo().ssn();
    return ssn != null && !ssn.isBlank();
  }

  @Override
  public Optional<Violation> evaluate(ApplicationData app) {
    if (app.spouseInfo() != null && SsnFormat.isValid(app.spouseInfo().ssn())) {
      return Optional.empty();
    }
    return Optional.of(
        new Violation(
            "spouseInfo.ssn",
            "Spouse SSN is not 9 digits.",
            "Enter the spouse's 9-digit SSN without dashes or spaces."));
  }
}
