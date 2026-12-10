package com.example.fafsa.rules;

import com.example.fafsa.engine.EditRule;
import com.example.fafsa.engine.Severity;
import com.example.fafsa.engine.Violation;
import com.example.fafsa.model.ApplicationData;
import com.example.fafsa.model.Income;
import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Checks reported incomes are not negative; missing income is another rule's concern. */
@Component
public class IncomeNonNegativeRule implements EditRule {

  private static final String STUDENT_FIELD = "income.studentIncome";
  private static final String PARENT_FIELD = "income.parentIncome";
  private static final String HOW_TO_FIX = "Enter 0 or a positive amount.";

  @Override
  public String id() {
    return "FAFSA-004";
  }

  @Override
  public String description() {
    return "Income values cannot be negative";
  }

  @Override
  public Severity severity() {
    return Severity.ERROR;
  }

  @Override
  public Optional<Violation> evaluate(ApplicationData app) {
    Income income = app == null ? null : app.income();
    if (income == null) {
      return Optional.empty();
    }
    boolean student = isNegative(income.studentIncome());
    boolean parent = isNegative(income.parentIncome());
    if (student && parent) {
      return Optional.of(
          // One violation, so the path is the enclosing object rather than a list of paths.
          violation("income", "Student income and parent income cannot be negative."));
    }
    if (student) {
      return Optional.of(violation(STUDENT_FIELD, "Student income cannot be negative."));
    }
    if (parent) {
      return Optional.of(violation(PARENT_FIELD, "Parent income cannot be negative."));
    }
    return Optional.empty();
  }

  private static boolean isNegative(BigDecimal amount) {
    return amount != null && amount.signum() < 0;
  }

  private static Violation violation(String field, String message) {
    return new Violation(field, message, HOW_TO_FIX);
  }
}
