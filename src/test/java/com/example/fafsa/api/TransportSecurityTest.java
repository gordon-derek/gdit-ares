package com.example.fafsa.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Security headers and the request size limit (set low here so tests stay small). */
@SpringBootTest(properties = "fafsa.http.max-request-size=1KB")
@AutoConfigureMockMvc
class TransportSecurityTest {

  @Autowired private MockMvc mockMvc;

  private static String applicationOfSize(int bytes) {
    String head = "{\"stateOfResidence\": \"CA\", \"padding\": \"";
    return head + "x".repeat(bytes - head.length() - 2) + "\"}";
  }

  private ResultActions postJson(String body, boolean https) throws Exception {
    return mockMvc.perform(
        post("/api/v1/validate")
            .secure(https)
            .header(RequestIds.HEADER, "sec-1")
            .contentType(MediaType.APPLICATION_JSON)
            .content(body));
  }

  @Test
  void everyResponseCarriesApiSecurityHeaders() throws Exception {
    postJson("{}", false)
        .andExpect(status().isOk())
        .andExpect(header().string("Cache-Control", "no-store"))
        .andExpect(header().string("X-Content-Type-Options", "nosniff"))
        .andExpect(
            header()
                .string("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'"))
        .andExpect(header().string("Referrer-Policy", "no-referrer"));
  }

  @Test
  void errorResponsesCarryThemToo() throws Exception {
    postJson("{", false)
        .andExpect(status().isBadRequest())
        .andExpect(header().string("Cache-Control", "no-store"))
        .andExpect(header().string("X-Content-Type-Options", "nosniff"));
  }

  @Test
  void hstsOnlyOverHttps() throws Exception {
    postJson("{}", true)
        .andExpect(
            header().string("Strict-Transport-Security", "max-age=31536000; includeSubDomains"));
    postJson("{}", false).andExpect(header().doesNotExist("Strict-Transport-Security"));
    mockMvc
        .perform(get("/health").secure(true))
        .andExpect(header().exists("Strict-Transport-Security"));
  }

  @Test
  void bodyAtTheLimitIsAccepted() throws Exception {
    postJson(applicationOfSize(1024), false).andExpect(status().isOk());
  }

  @Test
  void bodyOverTheLimitIs413WithRequestId() throws Exception {
    postJson(applicationOfSize(1025), false)
        .andExpect(status().isContentTooLarge())
        .andExpect(jsonPath("$.code").value("PAYLOAD_TOO_LARGE"))
        .andExpect(jsonPath("$.requestId").value("sec-1"))
        .andExpect(header().string(RequestIds.HEADER, "sec-1"))
        .andExpect(header().string("X-Content-Type-Options", "nosniff"));
  }
}
