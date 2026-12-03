package com.example.fafsa.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.fafsa.ApplicationFixtures;
import com.example.fafsa.model.ApplicationData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RuleEngineTest {

  private static final ApplicationData APP = ApplicationFixtures.valid().build();
  private static final Violation PROBLEM = new Violation("some.field", "is wrong", "fix it");

  /** A rule whose outcome is fixed up front; records every call so ordering can be checked. */
  private record FakeRule(
      String id, Severity severity, boolean applies, Violation violation, List<String> calls)
      implements EditRule {

    static FakeRule passing(String id, List<String> calls) {
      return new FakeRule(id, Severity.ERROR, true, null, calls);
    }

    static FakeRule failing(String id, Severity severity, List<String> calls) {
      return new FakeRule(id, severity, true, PROBLEM, calls);
    }

    static FakeRule notApplicable(String id, List<String> calls) {
      return new FakeRule(id, Severity.ERROR, false, PROBLEM, calls);
    }

    @Override
    public String description() {
      return "fake " + id;
    }

    @Override
    public boolean appliesTo(ApplicationData app) {
      return applies;
    }

    @Override
    public Optional<Violation> evaluate(ApplicationData app) {
      calls.add(id);
      return Optional.ofNullable(violation);
    }
  }

  private final List<String> calls = new ArrayList<>();

  private static RuleEngine engine(EditRule... rules) {
    return new RuleEngine(List.of(rules), new DefaultRuleSettings());
  }

  @Test
  void allPassingIsValid() {
    ValidationResult result =
        engine(FakeRule.passing("R-1", calls), FakeRule.passing("R-2", calls))
            .validate(APP, "req-1");

    assertThat(result.status()).isEqualTo(OverallStatus.VALID);
    assertThat(result.results())
        .extracting(RuleResult::status)
        .containsExactly(RuleStatus.PASSED, RuleStatus.PASSED);
    assertThat(result.results()).allSatisfy(r -> assertThat(r.violation()).isNull());
    assertThat(result.summary()).isEqualTo(new Summary(2, 0, 0, 0, 0));
  }

  @Test
  void anyErrorFailureIsInvalid() {
    ValidationResult result =
        engine(
                FakeRule.passing("R-1", calls),
                FakeRule.failing("R-2", Severity.ERROR, calls),
                FakeRule.failing("R-3", Severity.WARNING, calls))
            .validate(APP, "req-1");

    assertThat(result.status()).isEqualTo(OverallStatus.INVALID);
    assertThat(result.summary()).isEqualTo(new Summary(1, 2, 0, 1, 1));
    assertThat(result.results().get(1).violation()).isEqualTo(PROBLEM);
  }

  @Test
  void warningOnlyFailuresAreValidWithWarnings() {
    ValidationResult result =
        engine(FakeRule.passing("R-1", calls), FakeRule.failing("R-2", Severity.WARNING, calls))
            .validate(APP, "req-1");

    assertThat(result.status()).isEqualTo(OverallStatus.VALID_WITH_WARNINGS);
    assertThat(result.summary()).isEqualTo(new Summary(1, 1, 0, 0, 1));
  }

  @Test
  void ruleWhoseGuardIsFalseIsSkippedNotEvaluated() {
    ValidationResult result =
        engine(FakeRule.notApplicable("R-1", calls), FakeRule.passing("R-2", calls))
            .validate(APP, "req-1");

    assertThat(result.status()).isEqualTo(OverallStatus.VALID);
    assertThat(result.results().get(0).status()).isEqualTo(RuleStatus.SKIPPED);
    assertThat(result.results().get(0).violation()).isNull();
    assertThat(calls).containsExactly("R-2");
    assertThat(result.summary()).isEqualTo(new Summary(1, 0, 1, 0, 0));
  }

  @Test
  void doesNotStopAtFirstFailure() {
    ValidationResult result =
        engine(
                FakeRule.failing("R-1", Severity.ERROR, calls),
                FakeRule.failing("R-2", Severity.ERROR, calls),
                FakeRule.passing("R-3", calls))
            .validate(APP, "req-1");

    assertThat(calls).containsExactly("R-1", "R-2", "R-3");
    assertThat(result.results())
        .extracting(RuleResult::status)
        .containsExactly(RuleStatus.FAILED, RuleStatus.FAILED, RuleStatus.PASSED);
  }

  @Test
  void rulesRunAndReportInIdOrderRegardlessOfRegistrationOrder() {
    ValidationResult result =
        engine(
                FakeRule.passing("FAFSA-003", calls),
                FakeRule.passing("FAFSA-001", calls),
                FakeRule.passing("FAFSA-002", calls))
            .validate(APP, "req-1");

    assertThat(result.results())
        .extracting(RuleResult::ruleId)
        .containsExactly("FAFSA-001", "FAFSA-002", "FAFSA-003");
    assertThat(calls).containsExactly("FAFSA-001", "FAFSA-002", "FAFSA-003");
  }

  @Test
  void echoesRequestIdAndRuleSetVersion() {
    ValidationResult result = engine(FakeRule.passing("R-1", calls)).validate(APP, "req-42");

    assertThat(result.requestId()).isEqualTo("req-42");
    assertThat(result.ruleSetVersion()).isEqualTo(DefaultRuleSettings.RULE_SET_VERSION);
  }

  @Test
  void duplicateRuleIdsAreRejectedAtStartup() {
    assertThatThrownBy(() -> engine(FakeRule.passing("R-1", calls), FakeRule.passing("R-1", calls)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("R-1");
  }

  @Test
  void settingsCanDisableRulesAndOverrideSeverity() {
    RuleSettings settings =
        new RuleSettings() {
          final Set<String> disabled = Set.of("R-1");
          final Map<String, Severity> overrides = Map.of("R-2", Severity.WARNING);

          @Override
          public boolean isEnabled(String ruleId) {
            return !disabled.contains(ruleId);
          }

          @Override
          public Severity severityFor(EditRule rule) {
            return overrides.getOrDefault(rule.id(), rule.severity());
          }

          @Override
          public String ruleSetVersion() {
            return "test";
          }
        };

    ValidationResult result =
        new RuleEngine(
                List.of(
                    FakeRule.failing("R-1", Severity.ERROR, calls),
                    FakeRule.failing("R-2", Severity.ERROR, calls)),
                settings)
            .validate(APP, "req-1");

    assertThat(result.results()).extracting(RuleResult::ruleId).containsExactly("R-2");
    assertThat(result.results().get(0).severity()).isEqualTo(Severity.WARNING);
    assertThat(result.status()).isEqualTo(OverallStatus.VALID_WITH_WARNINGS);
    assertThat(calls).containsExactly("R-2");
  }

  @Test
  void settingsNamingAnUnknownRuleAreRejectedAtStartup() {
    RuleSettings typo =
        new DefaultRuleSettings() {
          @Override
          public Set<String> configuredRuleIds() {
            return Set.of("R-1", "R-9");
          }
        };

    assertThatThrownBy(() -> new RuleEngine(List.of(FakeRule.passing("R-1", calls)), typo))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("R-9");
  }

  @Test
  void noRulesMeansValid() {
    ValidationResult result = engine().validate(APP, "req-1");

    assertThat(result.status()).isEqualTo(OverallStatus.VALID);
    assertThat(result.results()).isEmpty();
  }
}
