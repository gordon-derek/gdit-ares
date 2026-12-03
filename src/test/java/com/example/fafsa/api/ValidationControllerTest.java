package com.example.fafsa.api;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.fafsa.Samples;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** HTTP contract: what is a 200, what is a 400 and what an error looks like. */
@SpringBootTest
@AutoConfigureMockMvc
class ValidationControllerTest {

  private static final String UUID = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

  @Autowired private MockMvc mockMvc;

  private ResultActions postJson(String body) throws Exception {
    return mockMvc.perform(
        post("/api/v1/validate").contentType(MediaType.APPLICATION_JSON).content(body));
  }

  @Test
  void parseableApplicationIs200WithResult() throws Exception {
    postJson(Samples.read(Samples.VALID))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.requestId").isString())
        .andExpect(jsonPath("$.ruleSetVersion").isString())
        .andExpect(jsonPath("$.status").isString())
        .andExpect(jsonPath("$.results").isArray());
  }

  @Test
  void semanticallyInvalidApplicationIsStill200() throws Exception {
    postJson(Samples.read(Samples.INVALID)).andExpect(status().isOk());
  }

  @Test
  void emptyObjectIs200() throws Exception {
    postJson("{}").andExpect(status().isOk());
  }

  @Test
  void unknownFieldsAreIgnoredForForwardCompatibility() throws Exception {
    postJson("{\"formVersion\": \"2028\", \"studentInfo\": {\"middleName\": \"Q\"}}")
        .andExpect(status().isOk());
  }

  @Test
  void suppliedRequestIdIsEchoedInHeaderAndBody() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/validate")
                .header(RequestIds.HEADER, "abc-123")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(header().string(RequestIds.HEADER, "abc-123"))
        .andExpect(jsonPath("$.requestId").value("abc-123"));
  }

  @Test
  void missingRequestIdIsGenerated() throws Exception {
    postJson("{}")
        .andExpect(header().string(RequestIds.HEADER, matchesPattern(UUID)))
        .andExpect(jsonPath("$.requestId").value(matchesPattern(UUID)));
  }

  @Test
  void malformedJsonIs400WithRequestId() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/validate")
                .header(RequestIds.HEADER, "bad-json-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"studentInfo\": {"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
        .andExpect(jsonPath("$.requestId").value("bad-json-1"))
        .andExpect(header().string(RequestIds.HEADER, "bad-json-1"));
  }

  @Test
  void missingBodyIs400() throws Exception {
    postJson("")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource(
      delimiter = '|',
      value = {
        "SSN as a number          | {\"studentInfo\": {\"ssn\": 123456789}}              | studentInfo.ssn",
        "count as a string        | {\"household\": {\"numberInHousehold\": \"4\"}}     | household.numberInHousehold",
        "count as a fraction      | {\"household\": {\"numberInCollege\": 2.5}}         | household.numberInCollege",
        "income as a string       | {\"income\": {\"studentIncome\": \"5000\"}}         | income.studentIncome",
        "section as a string      | {\"income\": \"lots\"}                              | income",
        "unparseable date         | {\"studentInfo\": {\"dateOfBirth\": \"2003-13-45\"}} | studentInfo.dateOfBirth",
        "date in another format   | {\"studentInfo\": {\"dateOfBirth\": \"05/15/2003\"}} | studentInfo.dateOfBirth",
        "unknown enum value       | {\"maritalStatus\": \"divorced\"}                   | maritalStatus",
      })
  void wrongJsonTypeIs400NamingTheField(String name, String body, String path) throws Exception {
    postJson(body)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
        .andExpect(
            jsonPath("$.details[0]")
                .value(matchesPattern("^" + path.replace(".", "\\.") + ": .+")));
  }

  @Test
  void unknownEnumValueListsAcceptedValues() throws Exception {
    postJson("{\"maritalStatus\": \"divorced\"}")
        .andExpect(
            jsonPath(
                "$.details", hasItem("maritalStatus: 'divorced' is not one of: single, married")));
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource(
      delimiter = '|',
      value = {
        "number for a string  | {\"studentInfo\": {\"ssn\": 123456789}}        | studentInfo.ssn: expected a string",
        "string for a number  | {\"household\": {\"numberInHousehold\": \"4\"}} | household.numberInHousehold: expected a number",
        "int overflow         | {\"household\": {\"numberInHousehold\": 2147483648}} | household.numberInHousehold: number is out of range",
        "bad date not echoed  | {\"studentInfo\": {\"dateOfBirth\": \"1999-99-99\"}} | studentInfo.dateOfBirth: not a valid date (expected YYYY-MM-DD)",
      })
  void typeErrorsReadCleanly(String name, String body, String detail) throws Exception {
    postJson(body)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.details[0]").value(detail));
  }

  @Test
  void echoedValuesAreCapped() throws Exception {
    postJson("{\"maritalStatus\": \"" + "x".repeat(5000) + "\"}")
        .andExpect(status().isBadRequest())
        .andExpect(
            jsonPath("$.details[0]")
                .value("maritalStatus: '" + "x".repeat(32) + "…' is not one of: single, married"));
  }

  @Test
  void nonJsonContentTypeIs415() throws Exception {
    mockMvc
        .perform(post("/api/v1/validate").contentType(MediaType.TEXT_PLAIN).content("hello"))
        .andExpect(status().isUnsupportedMediaType())
        .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
  }

  @Test
  void getIs405() throws Exception {
    mockMvc
        .perform(get("/api/v1/validate"))
        .andExpect(status().isMethodNotAllowed())
        .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
  }
}
