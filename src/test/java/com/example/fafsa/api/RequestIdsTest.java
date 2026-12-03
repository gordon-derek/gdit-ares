package com.example.fafsa.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class RequestIdsTest {

  private static final String OVER_64_CHARS =
      "xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx";

  @ParameterizedTest
  @ValueSource(strings = {"abc-123", "req_1.2", "0f8c1c4e-8d6f-4b5b-9a3e-2f1d4c5b6a7e"})
  void safeCallerIdsAreKept(String id) {
    assertThat(RequestIds.resolve(id)).isEqualTo(id);
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"has space", "line\nbreak", "<script>", OVER_64_CHARS})
  void missingOrUnsafeIdsAreReplacedWithUuid(String id) {
    String resolved = RequestIds.resolve(id);

    assertThat(resolved).isNotEqualTo(id);
    assertThat(UUID.fromString(resolved)).isNotNull();
  }
}
