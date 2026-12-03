package com.example.fafsa;

import com.example.fafsa.model.ApplicationData;
import com.example.fafsa.model.DependencyStatus;
import com.example.fafsa.model.Household;
import com.example.fafsa.model.Income;
import com.example.fafsa.model.MaritalStatus;
import com.example.fafsa.model.SpouseInfo;
import com.example.fafsa.model.StudentInfo;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * Test data. {@link #valid()} starts from the assignment's valid sample; each test changes only the
 * fields it is about, so the reason a rule fails is visible in the test itself.
 */
public final class ApplicationFixtures {

  /** "Today" for every date-based test. */
  public static final LocalDate TODAY = LocalDate.of(2026, 12, 2);

  public static final Clock CLOCK =
      Clock.fixed(TODAY.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC);

  private ApplicationFixtures() {}

  /** The assignment's valid sample: dependent, single, passes every rule. */
  public static Builder valid() {
    return new Builder();
  }

  /** An application with every section missing. */
  public static ApplicationData empty() {
    return new ApplicationData(null, null, null, null, null, null, null);
  }

  /** A complete, valid spouse. */
  public static SpouseInfo validSpouse() {
    return new SpouseInfo("Sam", "Smith", "987654321");
  }

  public static final class Builder {
    private StudentInfo studentInfo =
        new StudentInfo("Jane", "Smith", "123456789", LocalDate.of(2003, 5, 15));
    private DependencyStatus dependencyStatus = DependencyStatus.DEPENDENT;
    private MaritalStatus maritalStatus = MaritalStatus.SINGLE;
    private SpouseInfo spouseInfo;
    private Household household = new Household(4, 1);
    private Income income = new Income(new BigDecimal("5000"), new BigDecimal("65000"));
    private String stateOfResidence = "CA";

    private Builder() {}

    public Builder studentInfo(StudentInfo value) {
      studentInfo = value;
      return this;
    }

    public Builder ssn(String value) {
      studentInfo =
          new StudentInfo(
              studentInfo.firstName(), studentInfo.lastName(), value, studentInfo.dateOfBirth());
      return this;
    }

    public Builder dateOfBirth(LocalDate value) {
      studentInfo =
          new StudentInfo(
              studentInfo.firstName(), studentInfo.lastName(), studentInfo.ssn(), value);
      return this;
    }

    public Builder dependencyStatus(DependencyStatus value) {
      dependencyStatus = value;
      return this;
    }

    public Builder maritalStatus(MaritalStatus value) {
      maritalStatus = value;
      return this;
    }

    /** Married with the given spouse (which may be null or incomplete). */
    public Builder married(SpouseInfo spouse) {
      maritalStatus = MaritalStatus.MARRIED;
      spouseInfo = spouse;
      return this;
    }

    public Builder spouseInfo(SpouseInfo value) {
      spouseInfo = value;
      return this;
    }

    public Builder household(Household value) {
      household = value;
      return this;
    }

    public Builder household(Integer numberInHousehold, Integer numberInCollege) {
      return household(new Household(numberInHousehold, numberInCollege));
    }

    public Builder income(Income value) {
      income = value;
      return this;
    }

    /** Amounts as strings ({@code null} for missing) so tests read like the JSON. */
    public Builder income(String studentIncome, String parentIncome) {
      return income(new Income(money(studentIncome), money(parentIncome)));
    }

    public Builder stateOfResidence(String value) {
      stateOfResidence = value;
      return this;
    }

    public ApplicationData build() {
      return new ApplicationData(
          studentInfo,
          dependencyStatus,
          maritalStatus,
          spouseInfo,
          household,
          income,
          stateOfResidence);
    }

    private static BigDecimal money(String value) {
      return value == null ? null : new BigDecimal(value);
    }
  }
}
