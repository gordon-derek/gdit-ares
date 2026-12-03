package com.example.fafsa.rules;

import java.util.regex.Pattern;

/**
 * The one definition of a well-formed SSN, shared by the student (FAFSA-002) and spouse (FAFSA-008)
 * rules: exactly nine ASCII digits. Dashes, spaces and other separators are rejected rather than
 * stripped, so the stored value is always canonical.
 */
public final class SsnFormat {

  private static final Pattern NINE_DIGITS = Pattern.compile("[0-9]{9}");

  private SsnFormat() {}

  public static boolean isValid(String ssn) {
    return ssn != null && NINE_DIGITS.matcher(ssn).matches();
  }
}
