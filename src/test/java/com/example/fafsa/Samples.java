package com.example.fafsa;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** The two sample applications from the assignment, as test resources under {@code samples/}. */
public final class Samples {

  public static final String VALID = "samples/valid-application.json";
  public static final String INVALID = "samples/invalid-application.json";

  private Samples() {}

  public static String read(String resource) {
    try (InputStream in = Samples.class.getClassLoader().getResourceAsStream(resource)) {
      if (in == null) {
        throw new IllegalArgumentException("No test resource " + resource);
      }
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
