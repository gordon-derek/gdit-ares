package com.example.fafsa;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.fafsa.model.ApplicationData;
import com.example.fafsa.model.DependencyStatus;
import com.example.fafsa.model.SpouseInfo;
import java.time.Clock;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

/** Full stack: HTTP in, every real rule, JSON out. "Today" is pinned to 2026-12-02. */
@SpringBootTest
@AutoConfigureMockMvc
class EndToEndValidationTest {

  @TestConfiguration
  static class FixedClock {
    @Bean
    @Primary
    Clock fixedClock() {
      return ApplicationFixtures.CLOCK;
    }
  }

  @Autowired private MockMvc mockMvc;
  @Autowired private JsonMapper mapper;

  private ResultActions validate(String json) throws Exception {
    return mockMvc
        .perform(post("/api/v1/validate").contentType(MediaType.APPLICATION_JSON).content(json))
        .andExpect(status().isOk());
  }

  private ResultActions validate(ApplicationData app) throws Exception {
    return validate(mapper.writeValueAsString(app));
  }

  @Test
  void validSampleIsValid() throws Exception {
    validate(Samples.read(Samples.VALID))
        .andExpect(jsonPath("$.status").value("VALID"))
        .andExpect(jsonPath("$.ruleSetVersion").value("2027-28.1"))
        .andExpect(
            jsonPath("$.results[*].ruleId")
                .value(
                    contains(
                        "FAFSA-001",
                        "FAFSA-002",
                        "FAFSA-003",
                        "FAFSA-004",
                        "FAFSA-005",
                        "FAFSA-006",
                        "FAFSA-007",
                        "FAFSA-008",
                        "FAFSA-009",
                        "FAFSA-010",
                        "FAFSA-011")))
        .andExpect(
            jsonPath("$.results[*].status")
                .value(
                    contains(
                        "PASSED", "PASSED", "PASSED", "PASSED", "PASSED", "PASSED", "SKIPPED",
                        "SKIPPED", "PASSED", "PASSED", "PASSED")))
        .andExpect(jsonPath("$.summary.passed").value(9))
        .andExpect(jsonPath("$.summary.failed").value(0))
        .andExpect(jsonPath("$.summary.skipped").value(2));
  }

  @Test
  void invalidSampleFailsExactlyTheSevenRequiredRules() throws Exception {
    validate(Samples.read(Samples.INVALID))
        .andExpect(jsonPath("$.status").value("INVALID"))
        .andExpect(
            jsonPath("$.results[*].status")
                .value(
                    contains(
                        "FAILED", "FAILED", "FAILED", "FAILED", "FAILED", "FAILED", "FAILED",
                        "SKIPPED", "PASSED", "PASSED", "PASSED")))
        .andExpect(jsonPath("$.summary.passed").value(3))
        .andExpect(jsonPath("$.summary.failed").value(7))
        .andExpect(jsonPath("$.summary.skipped").value(1))
        .andExpect(jsonPath("$.summary.errors").value(7))
        .andExpect(jsonPath("$.summary.warnings").value(0))
        // Each failure says where and why, specifically enough to act on.
        .andExpect(jsonPath("$.results[0].violation.field").value("studentInfo.dateOfBirth"))
        .andExpect(
            jsonPath("$.results[0].violation.message")
                .value("Student is 11 years old; the minimum age is 14."))
        .andExpect(jsonPath("$.results[1].violation.field").value("studentInfo.ssn"))
        .andExpect(jsonPath("$.results[2].violation.field").value("income.parentIncome"))
        .andExpect(jsonPath("$.results[3].violation.field").value("income.studentIncome"))
        .andExpect(
            jsonPath("$.results[4].violation.message")
                .value("Number in college (5) exceeds number in household (2)."))
        .andExpect(
            jsonPath("$.results[5].violation.message").value("'XX' is not a valid US state code."))
        .andExpect(jsonPath("$.results[6].violation.field").value("spouseInfo"))
        .andExpect(jsonPath("$.results[*].violation.howToFix").isNotEmpty());
  }

  @Test
  void warningOnlyApplicationIsValidWithWarnings() throws Exception {
    ApplicationData app =
        ApplicationFixtures.valid()
            .married(new SpouseInfo("Sam", "Smith", "123-45-6789"))
            .dateOfBirth(LocalDate.of(1900, 1, 1))
            .build();

    validate(app)
        .andExpect(jsonPath("$.status").value("VALID_WITH_WARNINGS"))
        .andExpect(jsonPath("$.summary.errors").value(0))
        .andExpect(jsonPath("$.summary.warnings").value(2))
        .andExpect(jsonPath("$.results[7].ruleId").value("FAFSA-008"))
        .andExpect(jsonPath("$.results[7].severity").value("WARNING"))
        .andExpect(jsonPath("$.results[7].status").value("FAILED"))
        .andExpect(jsonPath("$.results[8].ruleId").value("FAFSA-009"))
        .andExpect(jsonPath("$.results[8].status").value("FAILED"));
  }

  @Test
  void emptyApplicationReportsMissingRequiredFields() throws Exception {
    validate("{}")
        .andExpect(jsonPath("$.status").value("INVALID"))
        .andExpect(
            jsonPath("$.results[?(@.status == 'FAILED')].ruleId")
                .value(contains("FAFSA-001", "FAFSA-002", "FAFSA-006", "FAFSA-010", "FAFSA-011")))
        .andExpect(jsonPath("$.results[0].violation.message").value("Date of birth is required."));
  }

  @Test
  void independentMarriedStudentNeedsSpouseButNotParentIncome() throws Exception {
    ApplicationData app =
        ApplicationFixtures.valid()
            .dependencyStatus(DependencyStatus.INDEPENDENT)
            .income("12000", null)
            .married(ApplicationFixtures.validSpouse())
            .build();

    validate(app)
        .andExpect(jsonPath("$.status").value("VALID"))
        .andExpect(jsonPath("$.results[2].status").value("SKIPPED"))
        .andExpect(jsonPath("$.results[6].status").value("PASSED"))
        .andExpect(jsonPath("$.results[7].status").value("PASSED"));
  }

  @Test
  void omittingDependencyStatusDoesNotSkipTheCheckSilently() throws Exception {
    // Dependent student's sample without dependencyStatus or parent income: FAFSA-003 cannot
    // apply, but FAFSA-010 makes the gap visible instead of returning VALID.
    validate(
            Samples.read(Samples.VALID)
                .replace("\"dependencyStatus\": \"dependent\",", "")
                .replace(",\n    \"parentIncome\": 65000", ""))
        .andExpect(jsonPath("$.status").value("INVALID"))
        .andExpect(jsonPath("$.results[2].status").value("SKIPPED"))
        .andExpect(jsonPath("$.results[9].ruleId").value("FAFSA-010"))
        .andExpect(jsonPath("$.results[9].status").value("FAILED"));
  }

  @Test
  void enumAndStateCaseDoNotMatter() throws Exception {
    validate(
            Samples.read(Samples.VALID)
                .replace("\"dependent\"", "\"DEPENDENT\"")
                .replace("\"single\"", "\"Single\"")
                .replace("\"CA\"", "\"ca\""))
        .andExpect(jsonPath("$.status").value("VALID"));
  }

  @Test
  void fourteenthBirthdayTodayIsOldEnough() throws Exception {
    validate(
            ApplicationFixtures.valid()
                .dateOfBirth(ApplicationFixtures.TODAY.minusYears(14))
                .build())
        .andExpect(jsonPath("$.results[0].status").value("PASSED"));
  }
}
