package com.example.fafsa.api;

import java.util.List;

/** A request the API refuses (400) for a reason other than unreadable JSON. */
public class BadRequestException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  private final String code;
  private final transient List<String> details;

  public BadRequestException(String code, String message, List<String> details) {
    super(message);
    this.code = code;
    this.details = List.copyOf(details);
  }

  public String code() {
    return code;
  }

  public List<String> details() {
    return details;
  }
}
