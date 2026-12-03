package com.example.fafsa.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.fafsa.Samples;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ValidationControllerTest {

  @Autowired private MockMvc mockMvc;

  @Test
  void stubAcceptsBothSamplesButDoesNotValidateYet() throws Exception {
    for (String sample : new String[] {Samples.VALID, Samples.INVALID}) {
      mockMvc
          .perform(
              post("/api/v1/validate")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(Samples.read(sample)))
          .andExpect(status().isNotImplemented());
    }
  }
}
