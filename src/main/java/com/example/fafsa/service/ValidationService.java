package com.example.fafsa.service;

import com.example.fafsa.engine.OverallStatus;
import com.example.fafsa.engine.RuleEngine;
import com.example.fafsa.engine.RuleResult;
import com.example.fafsa.engine.RuleStatus;
import com.example.fafsa.engine.ValidationResult;
import com.example.fafsa.model.ApplicationData;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Runs the engine and records the outcome. Logging and metrics live here, not in rules, so rules
 * stay pure. Each request gets one summary log line (ids and statuses only, never applicant data);
 * metrics count outcomes per application and per rule, so a rule that suddenly fails far more often
 * after a rule change shows up on a dashboard.
 */
@Service
public class ValidationService {

  private static final Logger log = LoggerFactory.getLogger(ValidationService.class);

  private final RuleEngine engine;
  private final MeterRegistry meters;
  private final Timer timer;

  public ValidationService(RuleEngine engine, MeterRegistry meters) {
    this.engine = engine;
    this.meters = meters;
    this.timer =
        Timer.builder("fafsa.validation.duration")
            .description("Time to run all rules on one application")
            .register(meters);
  }

  public ValidationResult validate(ApplicationData application, String requestId) {
    ValidationResult result = run(application, requestId);
    log.info(
        "Validated application: status={} failed={} ruleSet={}",
        result.status(),
        failedRuleIds(result),
        result.ruleSetVersion());
    return result;
  }

  /**
   * Validates each application independently; item {@code i} gets request id {@code
   * <requestId>-<i>} so its log line and result can be traced back to the batch. Results are in
   * submission order.
   */
  public List<ValidationResult> validateAll(List<ApplicationData> applications, String requestId) {
    List<ValidationResult> results =
        IntStream.range(0, applications.size())
            .mapToObj(i -> run(applications.get(i), requestId + "-" + i))
            .toList();
    log.info(
        "Validated batch: size={} statuses={} ruleSet={}",
        results.size(),
        statusCounts(results),
        results.isEmpty() ? "-" : results.get(0).ruleSetVersion());
    return results;
  }

  public static Map<OverallStatus, Long> statusCounts(List<ValidationResult> results) {
    Map<OverallStatus, Long> counts = new EnumMap<>(OverallStatus.class);
    for (OverallStatus s : OverallStatus.values()) {
      counts.put(s, results.stream().filter(r -> r.status() == s).count());
    }
    return counts;
  }

  private ValidationResult run(ApplicationData application, String requestId) {
    ValidationResult result = timer.record(() -> engine.validate(application, requestId));
    meters.counter("fafsa.validations", "status", result.status().name()).increment();
    for (RuleResult r : result.results()) {
      meters
          .counter("fafsa.rule.results", "rule", r.ruleId(), "status", r.status().name())
          .increment();
    }
    return result;
  }

  private static List<String> failedRuleIds(ValidationResult result) {
    return result.results().stream()
        .filter(r -> r.status() == RuleStatus.FAILED)
        .map(RuleResult::ruleId)
        .toList();
  }
}
