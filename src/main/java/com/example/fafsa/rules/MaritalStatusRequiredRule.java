package com.example.fafsa.rules;

import com.example.fafsa.engine.EditRule;
import com.example.fafsa.engine.Severity;
import com.example.fafsa.engine.Violation;
import com.example.fafsa.model.ApplicationData;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Marital status must be given. FAFSA-007 (spouse information) only applies to married students, so
 * without this rule an application could leave the status out and skip the spouse check.
 */
@Component
public class MaritalStatusRequiredRule implements EditRule {

  @Override
  public String id() {
    return "FAFSA-011";
  }

  @Override
  public String description() {
    return "Marital status is required";
  }

  @Override
  public Severity severity() {
    return Severity.ERROR;
  }

  @Override
  public Optional<Violation> evaluate(ApplicationData app) {
    if (app.maritalStatus() != null) {
      return Optional.empty();
    }
    return Optional.of(
        new Violation(
            "maritalStatus",
            "Marital status is required.",
            "Set marital status to single or married; it decides whether spouse information is"
                + " required."));
  }
}
