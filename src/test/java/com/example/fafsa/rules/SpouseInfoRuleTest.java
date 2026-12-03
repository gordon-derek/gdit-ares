package com.example.fafsa.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fafsa.ApplicationFixtures;
import com.example.fafsa.engine.Severity;
import com.example.fafsa.model.ApplicationData;
import com.example.fafsa.model.MaritalStatus;
import com.example.fafsa.model.SpouseInfo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SpouseInfoRuleTest {

  private static final String HOW_TO_FIX =
      "Provide the spouse's first name, last name and SSN, or check the marital status.";

  private final SpouseInfoRule rule = new SpouseInfoRule();

  @Test
  void metadata() {
    assertThat(rule.id()).isEqualTo("FAFSA-007");
    assertThat(rule.description()).isEqualTo("Married students must provide spouse information");
    assertThat(rule.severity()).isEqualTo(Severity.ERROR);
  }

  @Test
  void completeSpousePasses() {
    ApplicationData app =
        ApplicationFixtures.valid().married(ApplicationFixtures.validSpouse()).build();

    assertThat(rule.appliesTo(app)).isTrue();
    assertThat(rule.evaluate(app)).isEmpty();
  }

  @Test
  void malformedButPresentSsnPasses() {
    ApplicationData app =
        ApplicationFixtures.valid().married(new SpouseInfo("Sam", "Smith", "12-34")).build();

    assertThat(rule.evaluate(app)).isEmpty();
  }

  @Test
  void nullSpouseFails() {
    ApplicationData app = ApplicationFixtures.valid().married(null).build();

    assertThat(rule.evaluate(app))
        .hasValueSatisfying(v -> {
          assertThat(v.field()).isEqualTo("spouseInfo");
          assertThat(v.message())
              .isEqualTo("Spouse information is required when marital status is married.");
          assertThat(v.howToFix()).isEqualTo(HOW_TO_FIX);
        });
  }

  @ParameterizedTest
  @CsvSource(
      nullValues = "NULL",
      value = {
        "NULL,Smith,987654321,spouseInfo.firstName,first name",
        "'   ',Smith,987654321,spouseInfo.firstName,first name",
        "Sam,NULL,987654321,spouseInfo.lastName,last name",
        "Sam,'',987654321,spouseInfo.lastName,last name",
        "Sam,Smith,NULL,spouseInfo.ssn,SSN",
        "Sam,Smith,'  ',spouseInfo.ssn,SSN",
        "NULL,Smith,NULL,spouseInfo,first name and SSN",
        "NULL,NULL,987654321,spouseInfo,first name and last name",
        "Sam,NULL,NULL,spouseInfo,last name and SSN",
        "NULL,NULL,NULL,spouseInfo,'first name, last name and SSN'",
        "'','  ',NULL,spouseInfo,'first name, last name and SSN'"
      })
  void incompleteSpouseFails(
      String first, String last, String ssn, String expectedField, String expectedMissing) {
    ApplicationData app =
        ApplicationFixtures.valid().married(new SpouseInfo(first, last, ssn)).build();

    assertThat(rule.evaluate(app))
        .hasValueSatisfying(v -> {
          assertThat(v.field()).isEqualTo(expectedField);
          assertThat(v.message())
              .isEqualTo("Spouse information is incomplete: missing " + expectedMissing + ".");
          assertThat(v.howToFix()).isEqualTo(HOW_TO_FIX);
        });
  }

  @Test
  void singleOrUnknownMaritalStatusIsSkipped() {
    ApplicationData single =
        ApplicationFixtures.valid().maritalStatus(MaritalStatus.SINGLE).build();
    ApplicationData unknown = ApplicationFixtures.valid().maritalStatus(null).build();

    assertThat(rule.appliesTo(single)).isFalse();
    assertThat(rule.appliesTo(unknown)).isFalse();
    assertThat(rule.appliesTo(ApplicationFixtures.empty())).isFalse();
  }
}
