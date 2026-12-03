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
import com.example.fafsa.model.ApplicationData;
import com.example.fafsa.model.SpouseInfo;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Shows the FAFSA-008 guard stops a missing spouse SSN from being reported by both rules. */
class SpouseRulesInteractionTest {

  private final RuleEngine engine =
      new RuleEngine(List.of(new SpouseInfoRule(), new SpouseSsnRule()), new DefaultRuleSettings());

  private static RuleResult result(ValidationResult validation, String id) {
    return validation.results().stream()
        .filter(r -> r.ruleId().equals(id))
        .findFirst()
        .orElseThrow();
  }

  @Test
  void marriedWithoutSpouseReportsOnlyTheError() {
    ApplicationData app = ApplicationFixtures.valid().married(null).build();

    ValidationResult validation = engine.validate(app, "req");

    assertThat(result(validation, "FAFSA-007").status()).isEqualTo(RuleStatus.FAILED);
    assertThat(result(validation, "FAFSA-008").status()).isEqualTo(RuleStatus.SKIPPED);
    assertThat(validation.status()).isEqualTo(OverallStatus.INVALID);
  }

  @Test
  void marriedWithMalformedSsnReportsOnlyTheWarning() {
    ApplicationData app =
        ApplicationFixtures.valid().married(new SpouseInfo("Sam", "Smith", "123-45-6789")).build();

    ValidationResult validation = engine.validate(app, "req");

    assertThat(result(validation, "FAFSA-007").status()).isEqualTo(RuleStatus.PASSED);
    RuleResult ssn = result(validation, "FAFSA-008");
    assertThat(ssn.status()).isEqualTo(RuleStatus.FAILED);
    assertThat(ssn.severity()).isEqualTo(Severity.WARNING);
    assertThat(validation.status()).isEqualTo(OverallStatus.VALID_WITH_WARNINGS);
  }

  @Test
  void singleStudentSkipsBoth() {
    ValidationResult validation = engine.validate(ApplicationFixtures.valid().build(), "req");

    assertThat(result(validation, "FAFSA-007").status()).isEqualTo(RuleStatus.SKIPPED);
    assertThat(result(validation, "FAFSA-008").status()).isEqualTo(RuleStatus.SKIPPED);
    assertThat(validation.status()).isEqualTo(OverallStatus.VALID);
  }
}
