package com.example.fafsa.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fafsa.ApplicationFixtures;
import com.example.fafsa.engine.Severity;
import com.example.fafsa.engine.Violation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class StateCodeRuleTest {

  private final StateCodeRule rule = new StateCodeRule();

  @Test
  void exposesConstants() {
    assertThat(rule.id()).isEqualTo("FAFSA-006");
    assertThat(rule.description())
        .isEqualTo("State of legal residence must be a valid US state code");
    assertThat(rule.severity()).isEqualTo(Severity.ERROR);
    assertThat(rule.appliesTo(ApplicationFixtures.empty())).isTrue();
  }

  @Test
  void validSetHas50StatesAndDc() {
    assertThat(StateCodeRule.VALID_CODES).hasSize(51).contains("DC", "CA", "NY");
  }

  @ParameterizedTest
  @ValueSource(strings = {"CA", "ny", "DC"})
  void validCodesPass(String code) {
    assertThat(rule.evaluate(ApplicationFixtures.valid().stateOfResidence(code).build())).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"XX", "PR", "GU", "CAL", " CA", "AE"})
  void invalidCodesFailAndEchoValue(String code) {
    Violation violation =
        rule.evaluate(ApplicationFixtures.valid().stateOfResidence(code).build()).orElseThrow();

    assertThat(violation.field()).isEqualTo("stateOfResidence");
    assertThat(violation.message()).isEqualTo("'" + code + "' is not a valid US state code.");
    assertThat(violation.howToFix())
        .isEqualTo(
            "Use a two-letter postal code for one of the 50 states or DC, e.g. CA. US territories"
                + " are not accepted.");
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"   "})
  void missingOrBlankIsRequired(String code) {
    Violation violation =
        rule.evaluate(ApplicationFixtures.valid().stateOfResidence(code).build()).orElseThrow();

    assertThat(violation.field()).isEqualTo("stateOfResidence");
    assertThat(violation.message()).isEqualTo("State of legal residence is required.");
    assertThat(violation.howToFix())
        .isEqualTo(
            "Enter the two-letter postal code of the student's state of legal residence, e.g."
                + " CA.");
  }

  @Test
  void longInvalidValueIsTruncatedInTheMessage() {
    String huge = "A".repeat(10_000);
    var violation =
        new StateCodeRule()
            .evaluate(com.example.fafsa.ApplicationFixtures.valid().stateOfResidence(huge).build())
            .orElseThrow();

    org.assertj.core.api.Assertions.assertThat(violation.message())
        .isEqualTo("'" + "A".repeat(32) + "…' is not a valid US state code.");
  }
}
