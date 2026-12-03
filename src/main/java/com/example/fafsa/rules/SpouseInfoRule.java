package com.example.fafsa.rules;

import com.example.fafsa.engine.EditRule;
import com.example.fafsa.engine.Severity;
import com.example.fafsa.engine.Violation;
import com.example.fafsa.model.ApplicationData;
import com.example.fafsa.model.MaritalStatus;
import com.example.fafsa.model.SpouseInfo;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Married students must provide spouse first name, last name and SSN. Checks presence only; the SSN
 * format is FAFSA-008's job. Skipped unless the student is married.
 */
@Component
public class SpouseInfoRule implements EditRule {

  private static final String HOW_TO_FIX =
      "Provide the spouse's first name, last name and SSN, or check the marital status.";

  @Override
  public String id() {
    return "FAFSA-007";
  }

  @Override
  public String description() {
    return "Married students must provide spouse information";
  }

  @Override
  public Severity severity() {
    return Severity.ERROR;
  }

  @Override
  public boolean appliesTo(ApplicationData app) {
    return app.maritalStatus() == MaritalStatus.MARRIED;
  }

  @Override
  public Optional<Violation> evaluate(ApplicationData app) {
    SpouseInfo spouse = app.spouseInfo();
    if (spouse == null) {
      return Optional.of(
          new Violation(
              "spouseInfo",
              "Spouse information is required when marital status is married.",
              HOW_TO_FIX));
    }
    List<String> names = new ArrayList<>();
    List<String> paths = new ArrayList<>();
    if (isMissing(spouse.firstName())) {
      names.add("first name");
      paths.add("spouseInfo.firstName");
    }
    if (isMissing(spouse.lastName())) {
      names.add("last name");
      paths.add("spouseInfo.lastName");
    }
    if (isMissing(spouse.ssn())) {
      names.add("SSN");
      paths.add("spouseInfo.ssn");
    }
    if (names.isEmpty()) {
      return Optional.empty();
    }
    String field = paths.size() == 1 ? paths.get(0) : "spouseInfo";
    return Optional.of(
        new Violation(
            field, "Spouse information is incomplete: missing " + join(names) + ".", HOW_TO_FIX));
  }

  private static boolean isMissing(String value) {
    return value == null || value.isBlank();
  }

  private static String join(List<String> items) {
    if (items.size() == 1) {
      return items.get(0);
    }
    String head = String.join(", ", items.subList(0, items.size() - 1));
    return head + " and " + items.get(items.size() - 1);
  }
}
