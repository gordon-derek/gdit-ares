package com.example.fafsa.api;

import java.io.IOException;

/** Thrown while reading a request body that turns out to be over the size limit. */
public class RequestTooLargeException extends IOException {

  private static final long serialVersionUID = 1L;

  private final long limitBytes;

  public RequestTooLargeException(long limitBytes) {
    super("Request body exceeds " + limitBytes + " bytes");
    this.limitBytes = limitBytes;
  }

  public long limitBytes() {
    return limitBytes;
  }
}
