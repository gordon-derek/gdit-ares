package com.example.fafsa.service;

import com.example.fafsa.engine.RuleEngine;
import com.example.fafsa.engine.RuleResult;
import com.example.fafsa.engine.RuleStatus;
import com.example.fafsa.engine.ValidationResult;
import com.example.fafsa.model.ApplicationData;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Runs the engine and records the outcome. Logging lives here, not in rules, so rules stay pure and
 * every request gets exactly one summary line (ids and statuses only, never applicant data).
 */
@Service
public class ValidationService {

  private static final Logger log = LoggerFactory.getLogger(ValidationService.class);

  private final RuleEngine engine;

  public ValidationService(RuleEngine engine) {
    this.engine = engine;
  }

  public ValidationResult validate(ApplicationData application, String requestId) {
    ValidationResult result = engine.validate(application, requestId);
    log.info(
        "Validated application: status={} failed={} ruleSet={}",
        result.status(),
        failedRuleIds(result),
        result.ruleSetVersion());
    return result;
  }

  private static List<String> failedRuleIds(ValidationResult result) {
    return result.results().stream()
        .filter(r -> r.status() == RuleStatus.FAILED)
        .map(RuleResult::ruleId)
        .toList();
  }
}
