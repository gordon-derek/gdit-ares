package com.example.fafsa.rules;

import com.example.fafsa.engine.EditRule;
import com.example.fafsa.engine.Severity;
import com.example.fafsa.engine.Violation;
import com.example.fafsa.model.ApplicationData;
import com.example.fafsa.support.Echo;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Checks state of legal residence is one of the 50 states or DC. Case-insensitive but not trimmed;
 * territories and military codes are deliberately rejected.
 */
@Component
public class StateCodeRule implements EditRule {

  static final Set<String> VALID_CODES =
      Set.of(
          "AL", "AK", "AZ", "AR", "CA", "CO", "CT", "DE", "DC", "FL", "GA", "HI", "ID", "IL", "IN",
          "IA", "KS", "KY", "LA", "ME", "MD", "MA", "MI", "MN", "MS", "MO", "MT", "NE", "NV", "NH",
          "NJ", "NM", "NY", "NC", "ND", "OH", "OK", "OR", "PA", "RI", "SC", "SD", "TN", "TX", "UT",
          "VT", "VA", "WA", "WV", "WI", "WY");

  private static final String FIELD = "stateOfResidence";

  @Override
  public String id() {
    return "FAFSA-006";
  }

  @Override
  public String description() {
    return "State of legal residence must be a valid US state code";
  }

  @Override
  public Severity severity() {
    return Severity.ERROR;
  }

  @Override
  public Optional<Violation> evaluate(ApplicationData app) {
    String state = app == null ? null : app.stateOfResidence();
    if (state == null || state.isBlank()) {
      return Optional.of(
          new Violation(
              FIELD,
              "State of legal residence is required.",
              "Enter the two-letter postal code of the student's state of legal residence, e.g."
                  + " CA."));
    }
    if (!VALID_CODES.contains(state.toUpperCase(Locale.ROOT))) {
      return Optional.of(
          new Violation(
              FIELD,
              Echo.quoted(state) + " is not a valid US state code.",
              "Use a two-letter postal code for one of the 50 states or DC, e.g. CA. US"
                  + " territories are not accepted."));
    }
    return Optional.empty();
  }
}
