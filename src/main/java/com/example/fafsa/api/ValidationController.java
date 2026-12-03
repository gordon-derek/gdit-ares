package com.example.fafsa.api;

import com.example.fafsa.engine.ValidationResult;
import com.example.fafsa.model.ApplicationData;
import com.example.fafsa.service.ValidationService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class ValidationController {

  private final ValidationService service;
  private final int maxBatchSize;

  public ValidationController(
      ValidationService service, @Value("${fafsa.batch.max-size:1000}") int maxBatchSize) {
    this.service = service;
    this.maxBatchSize = maxBatchSize;
  }

  /**
   * Validates up to {@code fafsa.batch.max-size} applications. Each item is validated exactly as
   * the single endpoint would; a bad item never fails the batch, but a malformed batch (not an
   * array, empty, too large, null entries) is rejected as a whole with 400.
   */
  @PostMapping("/validate/batch")
  public BatchResponse validateBatch(@RequestBody BatchRequest batch, HttpServletRequest request) {
    List<ApplicationData> applications = batch.applications();
    if (applications == null || applications.isEmpty()) {
      throw new BadRequestException(
          "INVALID_BATCH", "applications must be a non-empty array.", List.of());
    }
    if (applications.size() > maxBatchSize) {
      throw new BadRequestException(
          "BATCH_TOO_LARGE",
          "A batch may hold at most " + maxBatchSize + " applications; split it up.",
          List.of("applications: " + applications.size() + " submitted"));
    }
    List<String> nulls =
        IntStream.range(0, applications.size())
            .filter(i -> applications.get(i) == null)
            .mapToObj(i -> "applications[" + i + "]: must be an object, not null")
            .toList();
    if (!nulls.isEmpty()) {
      throw new BadRequestException("INVALID_BATCH", "Every application must be an object.", nulls);
    }
    String requestId = RequestIds.current(request);
    List<ValidationResult> results = service.validateAll(applications, requestId);
    return new BatchResponse(
        requestId,
        ValidationService.statusCounts(results),
        IntStream.range(0, results.size())
            .mapToObj(i -> new BatchResponse.Item(i, results.get(i)))
            .toList());
  }

  /**
   * Validates one application. Always 200 once the body parses, whatever the rules find: rule
   * failures are the normal result of this endpoint, not an error.
   */
  @PostMapping("/validate")
  public ValidationResult validate(
      @RequestBody ApplicationData application, HttpServletRequest request) {
    return service.validate(application, RequestIds.current(request));
  }
}
