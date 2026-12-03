package com.example.fafsa.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fafsa.ApplicationFixtures;
import com.example.fafsa.engine.Severity;
import com.example.fafsa.engine.Violation;
import com.example.fafsa.model.ApplicationData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class StudentSsnRuleTest {

  private static final String HOW_TO_FIX =
      "Enter the student's 9-digit SSN without dashes or spaces, e.g. 123456789.";

  private final StudentSsnRule rule = new StudentSsnRule();

  @Test
  void exposesConstants() {
    assertThat(rule.id()).isEqualTo("FAFSA-002");
    assertThat(rule.description()).isEqualTo("Student SSN must be exactly 9 digits");
    assertThat(rule.severity()).isEqualTo(Severity.ERROR);
    assertThat(rule.appliesTo(ApplicationFixtures.empty())).isTrue();
  }

  @Test
  void validSsnPasses() {
    ApplicationData app = ApplicationFixtures.valid().ssn("123456789").build();
    assertThat(rule.evaluate(app)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"invalid", "12345678", "123-45-6789"})
  void malformedSsnFailsWithoutEchoingValue(String ssn) {
    ApplicationData app = ApplicationFixtures.valid().ssn(ssn).build();

    Violation violation = rule.evaluate(app).orElseThrow();

    assertThat(violation.field()).isEqualTo("studentInfo.ssn");
    assertThat(violation.message()).isEqualTo("Student SSN must be exactly 9 digits.");
    assertThat(violation.message()).doesNotContain(ssn);
    assertThat(violation.howToFix()).isEqualTo(HOW_TO_FIX);
  }

  @Test
  void missingStudentInfoIsRequired() {
    assertRequired(ApplicationFixtures.valid().studentInfo(null).build());
  }

  @Test
  void emptyApplicationIsRequired() {
    assertRequired(ApplicationFixtures.empty());
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "   "})
  void blankSsnIsRequired(String ssn) {
    assertRequired(ApplicationFixtures.valid().ssn(ssn).build());
  }

  @Test
  void nullSsnIsRequired() {
    assertRequired(ApplicationFixtures.valid().ssn(null).build());
  }

  private void assertRequired(ApplicationData app) {
    Violation violation = rule.evaluate(app).orElseThrow();

    assertThat(violation.field()).isEqualTo("studentInfo.ssn");
    assertThat(violation.message()).isEqualTo("Student SSN is required.");
    assertThat(violation.howToFix()).isEqualTo(HOW_TO_FIX);
  }
}
