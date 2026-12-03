package com.example.fafsa.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fafsa.ApplicationFixtures;
import com.example.fafsa.engine.Severity;
import com.example.fafsa.model.ApplicationData;
import com.example.fafsa.model.DependencyStatus;
import com.example.fafsa.model.Income;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ParentIncomeRuleTest {

  private final ParentIncomeRule rule = new ParentIncomeRule();

  @Test
  void metadata() {
    assertThat(rule.id()).isEqualTo("FAFSA-003");
    assertThat(rule.description()).isEqualTo("Dependent students must report parent income");
    assertThat(rule.severity()).isEqualTo(Severity.ERROR);
  }

  @ParameterizedTest
  @ValueSource(strings = {"65000", "0", "-1"})
  void dependentWithParentIncomePasses(String amount) {
    ApplicationData app = ApplicationFixtures.valid().income("5000", amount).build();

    assertThat(rule.appliesTo(app)).isTrue();
    assertThat(rule.evaluate(app)).isEmpty();
  }

  @Test
  void nullAmountFails() {
    ApplicationData app = ApplicationFixtures.valid().income("5000", null).build();

    assertThat(rule.evaluate(app))
        .hasValueSatisfying(v -> {
          assertThat(v.field()).isEqualTo("income.parentIncome");
          assertThat(v.message()).isEqualTo("Parent income is required for a dependent student.");
          assertThat(v.howToFix())
              .isEqualTo("Enter parent income (0 if none), or check the dependency status.");
        });
  }

  @Test
  void nullIncomeSectionFails() {
    ApplicationData app = ApplicationFixtures.valid().income((Income) null).build();

    assertThat(rule.evaluate(app))
        .hasValueSatisfying(v -> assertThat(v.field()).isEqualTo("income.parentIncome"));
  }

  @Test
  void independentStudentIsSkipped() {
    ApplicationData app =
        ApplicationFixtures.valid()
            .dependencyStatus(DependencyStatus.INDEPENDENT)
            .income("5000", null)
            .build();

    assertThat(rule.appliesTo(app)).isFalse();
  }

  @Test
  void nullDependencyStatusIsSkipped() {
    ApplicationData app = ApplicationFixtures.valid().dependencyStatus(null).build();

    assertThat(rule.appliesTo(app)).isFalse();
    assertThat(rule.appliesTo(ApplicationFixtures.empty())).isFalse();
  }
}
