package com.example.fafsa.api;

import com.example.fafsa.support.Echo;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import tools.jackson.core.JacksonException;
import tools.jackson.core.exc.InputCoercionException;
import tools.jackson.core.exc.StreamReadException;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.exc.MismatchedInputException;

/**
 * Turns request-level problems into an {@link ApiError} with the request id. Only problems with the
 * envelope (unreadable JSON, wrong JSON types, unparseable dates, unknown enum values) are errors;
 * content problems are rule failures in a 200 response.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

  @ExceptionHandler(HttpMessageNotReadableException.class)
  ResponseEntity<ApiError> unreadable(HttpMessageNotReadableException e, HttpServletRequest req) {
    for (Throwable t = e; t != null; t = t.getCause()) {
      if (t instanceof RequestTooLargeException tooLarge) {
        // A body without Content-Length that ran past the limit while being read.
        return error(
            HttpStatus.CONTENT_TOO_LARGE,
            RequestSizeLimitFilter.CODE,
            RequestSizeLimitFilter.message(tooLarge.limitBytes()),
            List.of(),
            req);
      }
    }
    List<String> details =
        e.getCause() instanceof JacksonException cause ? List.of(describe(cause)) : List.of();
    String message =
        details.isEmpty()
            ? "Request body is missing or is not JSON."
            : "Request body is not a well-formed application.";
    return error(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", message, details, req);
  }

  @ExceptionHandler(BadRequestException.class)
  ResponseEntity<ApiError> badRequest(BadRequestException e, HttpServletRequest req) {
    return error(HttpStatus.BAD_REQUEST, e.code(), e.getMessage(), e.details(), req);
  }

  @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
  ResponseEntity<ApiError> mediaType(HttpMediaTypeNotSupportedException e, HttpServletRequest req) {
    return error(
        HttpStatus.UNSUPPORTED_MEDIA_TYPE,
        "UNSUPPORTED_MEDIA_TYPE",
        "Send the application as application/json.",
        List.of(),
        req);
  }

  @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
  ResponseEntity<ApiError> method(
      HttpRequestMethodNotSupportedException e, HttpServletRequest req) {
    return error(
        HttpStatus.METHOD_NOT_ALLOWED,
        "METHOD_NOT_ALLOWED",
        e.getMethod() + " is not supported here.",
        List.of(),
        req);
  }

  @ExceptionHandler(NoResourceFoundException.class)
  ResponseEntity<ApiError> notFound(NoResourceFoundException e, HttpServletRequest req) {
    return error(HttpStatus.NOT_FOUND, "NOT_FOUND", "No such endpoint.", List.of(), req);
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<ApiError> unexpected(Exception e, HttpServletRequest req) {
    log.error("Unhandled error", e);
    return error(
        HttpStatus.INTERNAL_SERVER_ERROR,
        "INTERNAL_ERROR",
        "Unexpected error. Quote the request id when reporting it.",
        List.of(),
        req);
  }

  private static ResponseEntity<ApiError> error(
      HttpStatus status,
      String code,
      String message,
      List<String> details,
      HttpServletRequest req) {
    if (status.is4xxClientError()) {
      log.info("Rejected request: status={} code={}", status.value(), code);
    }
    return ResponseEntity.status(status)
        .body(new ApiError(RequestIds.current(req), code, message, details));
  }

  /** "path: reason" for a Jackson failure, without echoing internals. */
  static String describe(JacksonException e) {
    String path = path(e);
    String where = path.isEmpty() ? "" : path + ": ";
    if (e instanceof InvalidFormatException ife) {
      Class<?> target = ife.getTargetType();
      if (target != null && target.isEnum()) {
        String accepted =
            Arrays.stream(target.getEnumConstants())
                .map(c -> c.toString().toLowerCase(Locale.ROOT))
                .collect(Collectors.joining(", "));
        return where + Echo.quoted(ife.getValue()) + " is not one of: " + accepted;
      }
      if (target == LocalDate.class) {
        // The submitted text is not echoed: it is a (garbled) date of birth.
        return where + "not a valid date (expected YYYY-MM-DD)";
      }
      return where + "expected " + typeName(target);
    }
    if (e instanceof MismatchedInputException mie) {
      return where + "expected " + typeName(mie.getTargetType());
    }
    if (e instanceof InputCoercionException) {
      return where + "number is out of range";
    }
    if (e instanceof StreamReadException sre && sre.getLocation() != null) {
      return "malformed JSON at line "
          + sre.getLocation().getLineNr()
          + ", column "
          + sre.getLocation().getColumnNr();
    }
    return where + "could not be read";
  }

  private static String path(JacksonException e) {
    StringBuilder sb = new StringBuilder();
    for (JacksonException.Reference ref : e.getPath()) {
      if (ref.getPropertyName() != null) {
        sb.append(sb.isEmpty() ? "" : ".").append(ref.getPropertyName());
      } else if (ref.getIndex() >= 0) {
        sb.append('[').append(ref.getIndex()).append(']');
      }
    }
    return sb.toString();
  }

  private static String typeName(Class<?> type) {
    if (type == null) {
      return "value";
    }
    if (type == String.class) {
      return "a string";
    }
    if (Number.class.isAssignableFrom(type)) {
      return "a number";
    }
    if (type == LocalDate.class) {
      return "a date (YYYY-MM-DD)";
    }
    if (type.isArray() || Collection.class.isAssignableFrom(type)) {
      return "an array";
    }
    if (type.isRecord()) {
      return "an object";
    }
    return type.getSimpleName();
  }
}
