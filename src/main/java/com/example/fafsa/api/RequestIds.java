package com.example.fafsa.api;

import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * The one place request ids come from. A caller-supplied {@code X-Request-Id} is reused so ids line
 * up across services; anything missing or unsafe to log is replaced with a new UUID.
 */
public final class RequestIds {

  public static final String HEADER = "X-Request-Id";
  static final String ATTRIBUTE = RequestIds.class.getName();
  public static final String MDC_KEY = "requestId";

  private static final Pattern SAFE = Pattern.compile("[A-Za-z0-9._-]{1,64}");

  private RequestIds() {}

  /** The caller's id if it is short and log-safe, otherwise a fresh UUID. */
  public static String resolve(String header) {
    return header != null && SAFE.matcher(header).matches() ? header : UUID.randomUUID().toString();
  }

  /** The id assigned to this request by {@link RequestIdFilter}. */
  public static String current(HttpServletRequest request) {
    Object id = request.getAttribute(ATTRIBUTE);
    return id != null ? id.toString() : resolve(request.getHeader(HEADER));
  }
}
