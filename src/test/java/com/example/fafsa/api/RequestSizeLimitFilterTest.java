package com.example.fafsa.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.fafsa.config.HttpProperties;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.util.unit.DataSize;
import tools.jackson.databind.json.JsonMapper;

/** The no-Content-Length (chunked) path, which MockMvc cannot produce. */
class RequestSizeLimitFilterTest {

  private final RequestSizeLimitFilter filter =
      new RequestSizeLimitFilter(new HttpProperties(DataSize.ofBytes(10)), new JsonMapper());

  /** A request that declares no length, as a chunked upload does. */
  private static MockHttpServletRequest chunked(String body) {
    MockHttpServletRequest request =
        new MockHttpServletRequest("POST", "/api/v1/validate") {
          @Override
          public long getContentLengthLong() {
            return -1;
          }
        };
    request.setContent(body.getBytes(StandardCharsets.UTF_8));
    return request;
  }

  @Test
  void unknownLengthBodyUnderTheLimitReadsNormally() throws Exception {
    MockFilterChain chain = new MockFilterChain();

    filter.doFilter(chunked("0123456789"), new MockHttpServletResponse(), chain);

    HttpServletRequest seen = (HttpServletRequest) chain.getRequest();
    assertThat(new String(seen.getInputStream().readAllBytes(), StandardCharsets.UTF_8))
        .isEqualTo("0123456789");
  }

  @Test
  void unknownLengthBodyOverTheLimitFailsWhileReading() throws Exception {
    MockFilterChain chain = new MockFilterChain();

    filter.doFilter(chunked("0123456789X"), new MockHttpServletResponse(), chain);

    HttpServletRequest seen = (HttpServletRequest) chain.getRequest();
    assertThatThrownBy(() -> seen.getInputStream().readAllBytes())
        .isInstanceOf(RequestTooLargeException.class);
  }

  @Test
  void readerIsLimitedToo() throws Exception {
    MockFilterChain chain = new MockFilterChain();

    filter.doFilter(chunked("0123456789X"), new MockHttpServletResponse(), chain);

    HttpServletRequest seen = (HttpServletRequest) chain.getRequest();
    assertThatThrownBy(() -> seen.getReader().read(new char[64]))
        .isInstanceOf(RequestTooLargeException.class);
  }

  @Test
  void handlerTurnsAReadTimeOverflowInto413() {
    HttpMessageNotReadableException e =
        new HttpMessageNotReadableException(
            "I/O error",
            new RuntimeException(new RequestTooLargeException(10)),
            new MockHttpInputMessage(new byte[0]));

    ResponseEntity<ApiError> response =
        new ApiExceptionHandler().unreadable(e, new MockHttpServletRequest());

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONTENT_TOO_LARGE);
    assertThat(response.getBody().code()).isEqualTo("PAYLOAD_TOO_LARGE");
  }
}
