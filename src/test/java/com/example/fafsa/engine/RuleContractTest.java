package com.example.fafsa.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.example.fafsa.ApplicationFixtures;
import com.example.fafsa.model.ApplicationData;
import com.example.fafsa.model.DependencyStatus;
import com.example.fafsa.model.Household;
import com.example.fafsa.model.Income;
import com.example.fafsa.model.MaritalStatus;
import com.example.fafsa.model.SpouseInfo;
import com.example.fafsa.model.StudentInfo;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Checks every rule registered in the application context, so each new rule is covered without
 * writing anything here.
 */
@SpringBootTest
class RuleContractTest {

  /** Shapes of missing data every rule must handle without throwing. */
  private static final List<ApplicationData> SPARSE_APPLICATIONS =
      List.of(
          ApplicationFixtures.empty(),
          new ApplicationData(
              new StudentInfo(null, null, null, null),
              DependencyStatus.DEPENDENT,
              MaritalStatus.MARRIED,
              new SpouseInfo(null, null, null),
              new Household(null, null),
              new Income(null, null),
              null),
          new ApplicationData(
              null, DependencyStatus.INDEPENDENT, MaritalStatus.SINGLE, null, null, null, ""));

  @Autowired private RuleEngine engine;

  @Test
  void ruleIdsAreWellFormed() {
    assertThat(engine.rules()).allSatisfy(r -> assertThat(r.id()).matches("FAFSA-\\d{3}"));
  }

  @Test
  void rulesDescribeThemselves() {
    assertThat(engine.rules())
        .allSatisfy(r -> {
          assertThat(r.description()).isNotBlank();
          assertThat(r.severity()).isNotNull();
        });
  }

  @Test
  void rulesNeverThrowOnMissingData() {
    for (EditRule rule : engine.rules()) {
      for (ApplicationData app : SPARSE_APPLICATIONS) {
        assertThatCode(
                () -> {
                  if (rule.appliesTo(app)) {
                    rule.evaluate(app);
                  }
                })
            .as("%s on %s", rule.id(), app)
            .doesNotThrowAnyException();
      }
    }
  }

  @Test
  void failuresExplainWhatToFix() {
    for (EditRule rule : engine.rules()) {
      for (ApplicationData app : SPARSE_APPLICATIONS) {
        if (rule.appliesTo(app)) {
          rule.evaluate(app)
              .ifPresent(v -> {
                assertThat(v.field()).as("%s field", rule.id()).isNotBlank();
                assertThat(v.message()).as("%s message", rule.id()).isNotBlank();
                assertThat(v.howToFix()).as("%s howToFix", rule.id()).isNotBlank();
              });
        }
      }
    }
  }
}
