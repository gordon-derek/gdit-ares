package com.example.fafsa.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fafsa.ApplicationFixtures;
import com.example.fafsa.engine.Severity;
import com.example.fafsa.engine.Violation;
import com.example.fafsa.model.Household;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class HouseholdRuleTest {

  private final HouseholdRule rule = new HouseholdRule();

  @Test
  void metadata() {
    assertThat(rule.id()).isEqualTo("FAFSA-005");
    assertThat(rule.description()).isEqualTo("Number in college cannot exceed number in household");
    assertThat(rule.severity()).isEqualTo(Severity.ERROR);
  }

  @ParameterizedTest
  @CsvSource({"4, 1", "3, 3", "4, 0"})
  void passes(int household, int college) {
    var app = ApplicationFixtures.valid().household(household, college).build();
    assertThat(rule.appliesTo(app)).isTrue();
    assertThat(rule.evaluate(app)).isEmpty();
  }

  @Test
  void failsWhenCollegeExceedsHousehold() {
    var app = ApplicationFixtures.valid().household(2, 5).build();
    assertThat(rule.appliesTo(app)).isTrue();
    assertThat(rule.evaluate(app))
        .contains(
            new Violation(
                "household.numberInCollege",
                "Number in college (5) exceeds number in household (2).",
                "Number in college must not be more than number in household, which includes the"
                    + " student."));
  }

  @Test
  void doesNotApplyWhenDataIsMissing() {
    assertThat(rule.appliesTo(ApplicationFixtures.valid().household((Household) null).build()))
        .isFalse();
    assertThat(rule.appliesTo(ApplicationFixtures.valid().household(null, 1).build())).isFalse();
    assertThat(rule.appliesTo(ApplicationFixtures.valid().household(4, null).build())).isFalse();
    assertThat(rule.appliesTo(ApplicationFixtures.empty())).isFalse();
  }
}
