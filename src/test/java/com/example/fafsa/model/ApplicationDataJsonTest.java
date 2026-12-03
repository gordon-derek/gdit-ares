package com.example.fafsa.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.fafsa.Samples;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.json.JsonMapper;

/** Deserialization through the application's configured mapper (so YAML Jackson settings apply). */
@SpringBootTest
class ApplicationDataJsonTest {

  @Autowired private JsonMapper mapper;

  private ApplicationData parse(String json) {
    return mapper.readValue(json, ApplicationData.class);
  }

  @Test
  void validSampleDeserializesEveryField() {
    ApplicationData app = parse(Samples.read(Samples.VALID));

    assertThat(app.studentInfo())
        .isEqualTo(new StudentInfo("Jane", "Smith", "123456789", LocalDate.of(2003, 5, 15)));
    assertThat(app.dependencyStatus()).isEqualTo(DependencyStatus.DEPENDENT);
    assertThat(app.maritalStatus()).isEqualTo(MaritalStatus.SINGLE);
    assertThat(app.spouseInfo()).isNull();
    assertThat(app.household()).isEqualTo(new Household(4, 1));
    assertThat(app.income().studentIncome()).isEqualByComparingTo("5000");
    assertThat(app.income().parentIncome()).isEqualByComparingTo("65000");
    assertThat(app.stateOfResidence()).isEqualTo("CA");
  }

  @Test
  void invalidSampleDeserializesSoRulesCanReportIt() {
    ApplicationData app = parse(Samples.read(Samples.INVALID));

    // Semantic problems survive deserialization untouched; the rules judge them later.
    assertThat(app.studentInfo().ssn()).isEqualTo("invalid");
    assertThat(app.studentInfo().dateOfBirth()).isEqualTo(LocalDate.of(2015, 1, 1));
    assertThat(app.maritalStatus()).isEqualTo(MaritalStatus.MARRIED);
    assertThat(app.spouseInfo()).isNull();
    assertThat(app.household()).isEqualTo(new Household(2, 5));
    assertThat(app.income().studentIncome()).isEqualByComparingTo("-1000");
    assertThat(app.income().parentIncome()).isNull();
    assertThat(app.stateOfResidence()).isEqualTo("XX");
  }

  @Test
  void emptyObjectGivesAllNullSections() {
    assertThat(parse("{}"))
        .isEqualTo(new ApplicationData(null, null, null, null, null, null, null));
  }

  @Test
  void emptyNestedObjectsGiveAllNullFields() {
    ApplicationData app = parse("{\"studentInfo\": {}, \"household\": {}, \"income\": {}}");

    assertThat(app.studentInfo()).isEqualTo(new StudentInfo(null, null, null, null));
    assertThat(app.household()).isEqualTo(new Household(null, null));
    assertThat(app.income()).isEqualTo(new Income(null, null));
  }

  @ParameterizedTest
  @ValueSource(strings = {"dependent", "DEPENDENT", "Dependent"})
  void enumsAreCaseInsensitive(String value) {
    ApplicationData app = parse("{\"dependencyStatus\": \"" + value + "\"}");

    assertThat(app.dependencyStatus()).isEqualTo(DependencyStatus.DEPENDENT);
  }

  @Test
  void decimalIncomeKeepsExactValue() {
    ApplicationData app = parse("{\"income\": {\"studentIncome\": 1234.56}}");

    assertThat(app.income().studentIncome()).isEqualTo(new BigDecimal("1234.56"));
  }
}
