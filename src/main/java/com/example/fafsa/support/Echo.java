package com.example.fafsa.support;

/**
 * Quotes a submitted value for use in a message, capped in length so a huge input cannot make a
 * huge response. Never use it for SSNs, which are not echoed at all.
 */
public final class Echo {

  public static final int MAX_LENGTH = 32;

  private Echo() {}

  public static String quoted(Object value) {
    String s = String.valueOf(value);
    return "'" + (s.length() > MAX_LENGTH ? s.substring(0, MAX_LENGTH) + "…" : s) + "'";
  }
}
