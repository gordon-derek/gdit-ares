package com.example.fafsa.api;

import com.example.fafsa.model.ApplicationData;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class ValidationController {

  /**
   * Stub: accepts and deserializes an application but does not validate it yet. The rule engine is
   * wired in once it exists (PLAN.md commits 3 and 7).
   */
  @PostMapping("/validate")
  public ResponseEntity<Void> validate(@RequestBody ApplicationData application) {
    return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
  }
}
