package com.example.fafsa.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fafsa.ApplicationFixtures;
import com.example.fafsa.engine.Severity;
import com.example.fafsa.engine.Violation;
import com.example.fafsa.model.StudentInfo;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class StudentAgeRuleTest {

  private static final String FIELD = "studentInfo.dateOfBirth";

  private static StudentAgeRule ruleOn(String today) {
    return new StudentAgeRule(
        Clock.fixed(
            LocalDate.parse(today).atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC));
  }

  private static Optional<Violation> check(String today, String dob) {
    var app = ApplicationFixtures.valid().dateOfBirth(LocalDate.parse(dob)).build();
    return ruleOn(today).evaluate(app);
  }

  @Test
  void metadata() {
    var rule = ruleOn("2026-12-02");
    assertThat(rule.id()).isEqualTo("FAFSA-001");
    assertThat(rule.description()).isEqualTo("Student must be at least 14 years old");
    assertThat(rule.severity()).isEqualTo(Severity.ERROR);
    assertThat(rule.appliesTo(ApplicationFixtures.empty())).isTrue();
  }

  @ParameterizedTest
  @CsvSource({
    "2026-12-02, 2012-12-02", // 14th birthday today
    "2026-12-02, 2003-05-15",
    "2026-03-01, 2012-02-29" // leap-day birth, age 14 on 1 March
  })
  void passesWhenAtLeastFourteen(String today, String dob) {
    assertThat(check(today, dob)).isEmpty();
  }

  @ParameterizedTest
  @CsvSource({
    "2026-12-02, 2012-12-03, 13", // day before 14th birthday
    "2026-12-02, 2026-12-02, 0", // born today is age 0, not "future"
    "2026-12-02, 2015-01-01, 11", // spec sample
    "2026-02-28, 2012-02-29, 13" // leap-day birth, still 13 on 28 February
  })
  void failsWhenTooYoung(String today, String dob, int age) {
    assertThat(check(today, dob))
        .contains(
            new Violation(
                FIELD,
                "Student is " + age + " years old; the minimum age is 14.",
                "Check the date of birth; the student must be at least 14 years old."));
  }

  @Test
  void failsWhenDateOfBirthIsInTheFuture() {
    assertThat(check("2026-12-02", "2026-12-03"))
        .contains(
            new Violation(
                FIELD,
                "Date of birth is in the future.",
                "Check the date of birth; it cannot be later than today."));
  }

  @Test
  void failsWhenDateOfBirthIsMissing() {
    var app =
        ApplicationFixtures.valid()
            .studentInfo(new StudentInfo("Jane", "Smith", "123456789", null))
            .build();
    assertThat(ruleOn("2026-12-02").evaluate(app)).contains(required());
  }

  @Test
  void failsWhenStudentInfoIsMissing() {
    var app = ApplicationFixtures.valid().studentInfo(null).build();
    assertThat(ruleOn("2026-12-02").evaluate(app)).contains(required());
    assertThat(ruleOn("2026-12-02").evaluate(ApplicationFixtures.empty())).contains(required());
  }

  private static Violation required() {
    return new Violation(
        FIELD, "Date of birth is required.", "Enter the student's date of birth as YYYY-MM-DD.");
  }
}
