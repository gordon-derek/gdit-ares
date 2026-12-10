package com.example.fafsa.config;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Overrides in configuration change engine behaviour with no code change. */
@SpringBootTest(
    properties = {
      "fafsa.rules.version=test-2",
      "fafsa.rules.overrides[FAFSA-009].enabled=false",
      "fafsa.rules.overrides[FAFSA-002].severity=WARNING"
    })
@AutoConfigureMockMvc
class RuleConfigurationTest {

  /** The valid sample except for a malformed SSN (normally an ERROR). */
  private static final String BAD_SSN_ONLY =
      """
      {"studentInfo": {"firstName": "Jane", "lastName": "Smith", "ssn": "123-45-6789",
                       "dateOfBirth": "2003-05-15"},
       "dependencyStatus": "dependent", "maritalStatus": "single",
       "household": {"numberInHousehold": 4, "numberInCollege": 1},
       "income": {"studentIncome": 5000, "parentIncome": 65000},
       "stateOfResidence": "CA"}
      """;

  @Autowired private MockMvc mockMvc;

  private ResultActions validateBadSsn() throws Exception {
    return mockMvc.perform(
        post("/api/v1/validate").contentType(MediaType.APPLICATION_JSON).content(BAD_SSN_ONLY));
  }

  @Test
  void overridesChangeSeverityDisableRulesAndRelabelTheRuleSet() throws Exception {
    validateBadSsn()
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.ruleSetVersion").value("test-2"))
        // FAFSA-002 still fails, but as a WARNING, so the application is no longer INVALID.
        .andExpect(jsonPath("$.status").value("VALID_WITH_WARNINGS"))
        .andExpect(jsonPath("$.results[1].ruleId").value("FAFSA-002"))
        .andExpect(jsonPath("$.results[1].severity").value("WARNING"))
        // FAFSA-009 is disabled: left out entirely, not reported as SKIPPED.
        .andExpect(jsonPath("$.results[*].ruleId", not(hasItem("FAFSA-009"))))
        .andExpect(jsonPath("$.results.length()").value(10));
  }

  @Test
  void metricsCountOutcomesPerRule() throws Exception {
    validateBadSsn().andExpect(status().isOk());

    mockMvc
        .perform(get("/metrics/fafsa.rule.results?tag=rule:FAFSA-002&tag=status:FAILED"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.measurements[0].value").value(greaterThanOrEqualTo(1.0)));
    mockMvc
        .perform(get("/metrics/fafsa.validations"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.availableTags[*].tag", contains("status")));
  }
}
