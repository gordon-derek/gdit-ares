package com.example.fafsa.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fafsa.ApplicationFixtures;
import com.example.fafsa.engine.Severity;
import com.example.fafsa.engine.Violation;
import com.example.fafsa.model.Income;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class IncomeNonNegativeRuleTest {

  private final IncomeNonNegativeRule rule = new IncomeNonNegativeRule();

  @Test
  void exposesConstants() {
    assertThat(rule.id()).isEqualTo("FAFSA-004");
    assertThat(rule.description()).isEqualTo("Income values cannot be negative");
    assertThat(rule.severity()).isEqualTo(Severity.ERROR);
    assertThat(rule.appliesTo(ApplicationFixtures.empty())).isTrue();
  }

  @ParameterizedTest
  @CsvSource({"5000, 60000", "0, 0", "0.00, 100"})
  void nonNegativeAmountsPass(String student, String parent) {
    assertThat(rule.evaluate(ApplicationFixtures.valid().income(student, parent).build()))
        .isEmpty();
  }

  @Test
  void nullSectionPasses() {
    assertThat(rule.evaluate(ApplicationFixtures.valid().income((Income) null).build())).isEmpty();
    assertThat(rule.evaluate(ApplicationFixtures.empty())).isEmpty();
  }

  @Test
  void nullAmountsPass() {
    assertThat(rule.evaluate(ApplicationFixtures.valid().income(null, null).build())).isEmpty();
    assertThat(rule.evaluate(ApplicationFixtures.valid().income("5000", null).build())).isEmpty();
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "-1000|5000|income.studentIncome|Student income cannot be negative.",
        "5000|-0.01|income.parentIncome|Parent income cannot be negative.",
        "-1|-2|income.studentIncome, income.parentIncome|"
            + "Student income and parent income cannot be negative."
      })
  void negativeAmountsFail(String student, String parent, String field, String message) {
    Violation violation =
        rule.evaluate(ApplicationFixtures.valid().income(student, parent).build()).orElseThrow();

    assertThat(violation.field()).isEqualTo(field);
    assertThat(violation.message()).isEqualTo(message);
    assertThat(violation.howToFix()).isEqualTo("Enter 0 or a positive amount.");
  }
}
