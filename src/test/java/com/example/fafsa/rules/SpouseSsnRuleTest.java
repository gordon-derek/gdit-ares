package com.example.fafsa.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fafsa.ApplicationFixtures;
import com.example.fafsa.engine.Severity;
import com.example.fafsa.model.ApplicationData;
import com.example.fafsa.model.MaritalStatus;
import com.example.fafsa.model.SpouseInfo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class SpouseSsnRuleTest {

  private final SpouseSsnRule rule = new SpouseSsnRule();

  private static ApplicationData marriedTo(String ssn) {
    return ApplicationFixtures.valid().married(new SpouseInfo("Sam", "Smith", ssn)).build();
  }

  @Test
  void metadata() {
    assertThat(rule.id()).isEqualTo("FAFSA-008");
    assertThat(rule.description()).isEqualTo("Spouse SSN should be exactly 9 digits");
    assertThat(rule.severity()).isEqualTo(Severity.WARNING);
  }

  @Test
  void nineDigitsPass() {
    ApplicationData app = marriedTo("987654321");

    assertThat(rule.appliesTo(app)).isTrue();
    assertThat(rule.evaluate(app)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"987-65-4321", "98765432", "9876543210", "98765432a", "98 76 54 321"})
  void malformedSsnFailsWithoutEchoingIt(String ssn) {
    ApplicationData app = marriedTo(ssn);

    assertThat(rule.appliesTo(app)).isTrue();
    assertThat(rule.evaluate(app))
        .hasValueSatisfying(v -> {
          assertThat(v.field()).isEqualTo("spouseInfo.ssn");
          assertThat(v.message()).isEqualTo("Spouse SSN is not 9 digits.");
          assertThat(v.howToFix())
              .isEqualTo("Enter the spouse's 9-digit SSN without dashes or spaces.");
          assertThat(v.message()).doesNotContain(ssn);
          assertThat(v.howToFix()).doesNotContain(ssn);
        });
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"   "})
  void missingSsnIsSkipped(String ssn) {
    assertThat(rule.appliesTo(marriedTo(ssn))).isFalse();
  }

  @Test
  void singleOrNullSpouseIsSkipped() {
    ApplicationData single =
        ApplicationFixtures.valid()
            .maritalStatus(MaritalStatus.SINGLE)
            .spouseInfo(ApplicationFixtures.validSpouse())
            .build();

    assertThat(rule.appliesTo(single)).isFalse();
    assertThat(rule.appliesTo(ApplicationFixtures.valid().married(null).build())).isFalse();
    assertThat(rule.appliesTo(ApplicationFixtures.empty())).isFalse();
  }
}
