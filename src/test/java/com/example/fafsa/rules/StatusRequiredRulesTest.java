package com.example.fafsa.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fafsa.ApplicationFixtures;
import com.example.fafsa.engine.DefaultRuleSettings;
import com.example.fafsa.engine.OverallStatus;
import com.example.fafsa.engine.RuleEngine;
import com.example.fafsa.engine.RuleResult;
import com.example.fafsa.engine.RuleStatus;
import com.example.fafsa.engine.Severity;
import com.example.fafsa.engine.ValidationResult;
import com.example.fafsa.engine.Violation;
import com.example.fafsa.model.ApplicationData;
import com.example.fafsa.model.DependencyStatus;
import com.example.fafsa.model.MaritalStatus;
import java.util.List;
import org.junit.jupiter.api.Test;

class StatusRequiredRulesTest {

  private final DependencyStatusRequiredRule dependency = new DependencyStatusRequiredRule();
  private final MaritalStatusRequiredRule marital = new MaritalStatusRequiredRule();

  @Test
  void metadata() {
    assertThat(dependency.id()).isEqualTo("FAFSA-010");
    assertThat(marital.id()).isEqualTo("FAFSA-011");
    assertThat(dependency.severity()).isEqualTo(Severity.ERROR);
    assertThat(marital.severity()).isEqualTo(Severity.ERROR);
  }

  @Test
  void presentStatusesPass() {
    for (DependencyStatus d : DependencyStatus.values()) {
      assertThat(dependency.evaluate(ApplicationFixtures.valid().dependencyStatus(d).build()))
          .isEmpty();
    }
    for (MaritalStatus m : MaritalStatus.values()) {
      assertThat(marital.evaluate(ApplicationFixtures.valid().maritalStatus(m).build())).isEmpty();
    }
  }

  @Test
  void missingDependencyStatusFails() {
    Violation v =
        dependency
            .evaluate(ApplicationFixtures.valid().dependencyStatus(null).build())
            .orElseThrow();

    assertThat(v.field()).isEqualTo("dependencyStatus");
    assertThat(v.message()).isEqualTo("Dependency status is required.");
  }

  @Test
  void missingMaritalStatusFails() {
    Violation v =
        marital.evaluate(ApplicationFixtures.valid().maritalStatus(null).build()).orElseThrow();

    assertThat(v.field()).isEqualTo("maritalStatus");
    assertThat(v.message()).isEqualTo("Marital status is required.");
  }

  /** The hole these rules close: leaving the status out used to skip the conditional rule. */
  @Test
  void omittingDependencyStatusNoLongerDodgesParentIncome() {
    ApplicationData app =
        ApplicationFixtures.valid().dependencyStatus(null).income("5000", null).build();
    RuleEngine engine =
        new RuleEngine(List.of(new ParentIncomeRule(), dependency), new DefaultRuleSettings());

    ValidationResult result = engine.validate(app, "req-1");

    assertThat(result.results())
        .extracting(RuleResult::ruleId, RuleResult::status)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple("FAFSA-003", RuleStatus.SKIPPED),
            org.assertj.core.groups.Tuple.tuple("FAFSA-010", RuleStatus.FAILED));
    assertThat(result.status()).isEqualTo(OverallStatus.INVALID);
  }
}
