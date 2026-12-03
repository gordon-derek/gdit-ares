package com.example.fafsa.rules;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class SsnFormatTest {

  @ParameterizedTest
  @ValueSource(strings = {"123456789", "000000000"})
  void nineDigitsAreValid(String ssn) {
    assertThat(SsnFormat.isValid(ssn)).isTrue();
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(
      strings = {
        "invalid",
        "12345678", // 8 digits
        "1234567890", // 10 digits
        "123-45-6789", // dashes are not normalized
        "123 45 6789",
        " 123456789", // surrounding whitespace is not trimmed
        "123456789 ",
        "12345678a",
        "١٢٣٤٥٦٧٨٩" // non-ASCII digits
      })
  void anythingElseIsInvalid(String ssn) {
    assertThat(SsnFormat.isValid(ssn)).isFalse();
  }
}
