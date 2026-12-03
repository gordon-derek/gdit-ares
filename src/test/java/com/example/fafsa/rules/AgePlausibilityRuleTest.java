package com.example.fafsa.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fafsa.ApplicationFixtures;
import com.example.fafsa.engine.Severity;
import com.example.fafsa.engine.Violation;
import com.example.fafsa.model.StudentInfo;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AgePlausibilityRuleTest {

  private final AgePlausibilityRule rule = new AgePlausibilityRule(ApplicationFixtures.CLOCK);

  @Test
  void metadata() {
    assertThat(rule.id()).isEqualTo("FAFSA-009");
    assertThat(rule.description()).isEqualTo("Student age should not exceed 120 years");
    assertThat(rule.severity()).isEqualTo(Severity.WARNING);
  }

  @ParameterizedTest
  @CsvSource({"1906-12-02", "2003-05-15", "2026-12-02"})
  void passes(String dob) {
    var app = ApplicationFixtures.valid().dateOfBirth(LocalDate.parse(dob)).build();
    assertThat(rule.appliesTo(app)).isTrue();
    assertThat(rule.evaluate(app)).isEmpty();
  }

  @ParameterizedTest
  @CsvSource({"1905-12-02, 121", "1800-01-01, 226"})
  void failsWhenOverOneTwenty(String dob, int age) {
    var app = ApplicationFixtures.valid().dateOfBirth(LocalDate.parse(dob)).build();
    assertThat(rule.appliesTo(app)).isTrue();
    assertThat(rule.evaluate(app))
        .contains(
            new Violation(
                "studentInfo.dateOfBirth",
                "Student would be " + age + " years old, which is unlikely.",
                "Check the year of birth for a typo."));
  }

  @Test
  void doesNotApplyWithoutUsableDateOfBirth() {
    assertThat(rule.appliesTo(ApplicationFixtures.valid().studentInfo(null).build())).isFalse();
    var noDob =
        ApplicationFixtures.valid()
            .studentInfo(new StudentInfo("Jane", "Smith", "123456789", null))
            .build();
    assertThat(rule.appliesTo(noDob)).isFalse();
    var future = ApplicationFixtures.valid().dateOfBirth(LocalDate.of(2026, 12, 3)).build();
    assertThat(rule.appliesTo(future)).isFalse();
    assertThat(rule.appliesTo(ApplicationFixtures.empty())).isFalse();
  }
}
