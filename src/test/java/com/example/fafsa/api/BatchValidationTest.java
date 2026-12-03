package com.example.fafsa.api;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.fafsa.Samples;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(properties = "fafsa.batch.max-size=3")
@AutoConfigureMockMvc
class BatchValidationTest {

  private static final String VALID = Samples.read(Samples.VALID);
  private static final String INVALID = Samples.read(Samples.INVALID);

  @Autowired private MockMvc mockMvc;

  private ResultActions postBatch(String body) throws Exception {
    return mockMvc.perform(
        post("/api/v1/validate/batch")
            .header(RequestIds.HEADER, "batch-1")
            .contentType(MediaType.APPLICATION_JSON)
            .content(body));
  }

  private static String batchOf(String... applications) {
    return "{\"applications\": [" + String.join(",", applications) + "]}";
  }

  @Test
  void eachItemIsValidatedIndependentlyInSubmissionOrder() throws Exception {
    postBatch(batchOf(VALID, INVALID, "{}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.requestId").value("batch-1"))
        .andExpect(jsonPath("$.items[*].index").value(contains(0, 1, 2)))
        .andExpect(
            jsonPath("$.items[*].result.status").value(contains("VALID", "INVALID", "INVALID")))
        .andExpect(
            jsonPath("$.items[*].result.requestId")
                .value(contains("batch-1-0", "batch-1-1", "batch-1-2")))
        .andExpect(jsonPath("$.items[1].result.summary.failed").value(7))
        .andExpect(jsonPath("$.statusCounts.VALID").value(1))
        .andExpect(jsonPath("$.statusCounts.INVALID").value(2))
        .andExpect(jsonPath("$.statusCounts.VALID_WITH_WARNINGS").value(0));
  }

  @Test
  void batchAtTheLimitIsAccepted() throws Exception {
    postBatch(batchOf(VALID, VALID, VALID)).andExpect(status().isOk());
  }

  @Test
  void batchOverTheLimitIsRejected() throws Exception {
    postBatch(batchOf(VALID, VALID, VALID, VALID))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("BATCH_TOO_LARGE"))
        .andExpect(jsonPath("$.requestId").value("batch-1"));
  }

  @Test
  void emptyOrMissingApplicationsAreRejected() throws Exception {
    postBatch(batchOf())
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_BATCH"));
    postBatch("{}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_BATCH"));
  }

  @Test
  void applicationsThatIsNotAnArrayIsRejected() throws Exception {
    postBatch("{\"applications\": \"x\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.details[0]").value("applications: expected an array"));
  }

  @Test
  void nullEntriesAreRejectedByIndex() throws Exception {
    postBatch(batchOf(VALID, "null"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_BATCH"))
        .andExpect(jsonPath("$.details[0]").value("applications[1]: must be an object, not null"));
  }

  @Test
  void wrongTypeInsideAnItemNamesItsIndex() throws Exception {
    postBatch(batchOf(VALID, "{\"studentInfo\": {\"ssn\": 123456789}}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
        .andExpect(jsonPath("$.details[0]").value(startsWith("applications[1].studentInfo.ssn: ")));
  }
}
