package com.example.fafsa.api;

import com.example.fafsa.engine.ValidationResult;
import com.example.fafsa.model.ApplicationData;
import com.example.fafsa.service.ValidationService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class ValidationController {

  private final ValidationService service;

  public ValidationController(ValidationService service) {
    this.service = service;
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
