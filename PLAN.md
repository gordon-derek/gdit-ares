# FAFSA Edit Rule Processor: Plan

Stack: Java 21, Spring Boot 4 (4.2.x), JUnit 5, AssertJ, MockMvc. Build tool: Maven, run through the wrapper (`./mvnw`). See DECISIONS.md.

## 1. Model

### 1.1 Request model (Java records, package `model`)

All fields are nullable wrapper types so missing data reaches the engine instead of failing at deserialization.

| Record | Fields |
|---|---|
| `ApplicationData` | `StudentInfo studentInfo`, `DependencyStatus dependencyStatus`, `MaritalStatus maritalStatus`, `SpouseInfo spouseInfo`, `Household household`, `Income income`, `String stateOfResidence` |
| `StudentInfo` | `String firstName`, `String lastName`, `String ssn`, `LocalDate dateOfBirth` |
| `SpouseInfo` | `String firstName`, `String lastName`, `String ssn` |
| `Household` | `Integer numberInHousehold`, `Integer numberInCollege` |
| `Income` | `BigDecimal studentIncome`, `BigDecimal parentIncome` |

Enums: `DependencyStatus { DEPENDENT, INDEPENDENT }`, `MaritalStatus { SINGLE, MARRIED }`. Jackson is case-insensitive for enums.

Envelope vs edit split:
- **400 (envelope):** malformed JSON, wrong JSON types, unparseable `dateOfBirth`, unknown enum value.
- **200 (edits):** everything semantic, such as `"ssn": "invalid"`, negative income, `"XX"` state, missing sections.
- The sample invalid application must return 200 with 7 failed rules.

Money is `BigDecimal`, not `double`.

### 1.2 Rule model (package `engine`)

```java
enum Severity   { ERROR, WARNING }
enum RuleStatus { PASSED, FAILED, SKIPPED }

interface EditRule {
    String id();                      // stable, e.g. "FAFSA-001"
    String description();
    Severity severity();
    boolean appliesTo(ApplicationData app);                // guard; false => SKIPPED
    Optional<Violation> evaluate(ApplicationData app);     // empty => PASSED
}

record Violation(String field, String message, String howToFix) {}
```

Each rule is a `@Component`. The engine takes `List<EditRule>` by constructor injection, so adding a rule means adding one class and one test.

### 1.3 Result model

```java
enum OverallStatus { VALID, VALID_WITH_WARNINGS, INVALID }

record RuleResult(String ruleId, String description, Severity severity,
                  RuleStatus status, Violation violation /* null unless FAILED */) {}

record ValidationResult(String requestId, String ruleSetVersion,
                        OverallStatus status, Summary summary,
                        List<RuleResult> results) {}

record Summary(int passed, int failed, int skipped, int errors, int warnings) {}

record BatchRequest(List<ApplicationData> applications) {}
record BatchResponse(String requestId, Map<OverallStatus, Long> statusCounts, List<Item> items) {
    record Item(int index, ValidationResult result) {}
}

record ApiError(String requestId, String code, String message, List<String> details) {}
```

Overall status:
- `INVALID` if any ERROR-severity rule failed.
- `VALID_WITH_WARNINGS` if only WARNING-severity rules failed.
- `VALID` otherwise.

Results are returned for every rule in stable id order, including `PASSED` and `SKIPPED`.

### 1.4 The rules (7 required, 2 warnings, 2 status checks)

| Id | Rule | Severity | Applies when | Field | Fails when |
|---|---|---|---|---|---|
| FAFSA-001 | Student age | ERROR | always | `studentInfo.dateOfBirth` | DOB missing, DOB in the future, or age < 14 on `Clock` today |
| FAFSA-002 | SSN format | ERROR | always | `studentInfo.ssn` | missing or not exactly 9 digits |
| FAFSA-003 | Parent income required | ERROR | dependent | `income.parentIncome` | missing |
| FAFSA-004 | Income non-negative | ERROR | always | `income.studentIncome`, `income.parentIncome`, or `income` if both | either present value < 0 (null values pass here) |
| FAFSA-005 | College <= household | ERROR | both counts present | `household.numberInCollege` | `numberInCollege` > `numberInHousehold` |
| FAFSA-006 | State code | ERROR | always | `stateOfResidence` | missing or not in 50 states + DC |
| FAFSA-007 | Spouse info required | ERROR | married | `spouseInfo` | missing, or name or SSN blank |
| FAFSA-008 | Spouse SSN format | WARNING | married and spouse SSN present | `spouseInfo.ssn` | not exactly 9 digits |
| FAFSA-009 | Age plausibility | WARNING | DOB present and not in the future | `studentInfo.dateOfBirth` | age > 120 on `Clock` today |
| FAFSA-010 | Dependency status required | ERROR | always | `dependencyStatus` | missing |
| FAFSA-011 | Marital status required | ERROR | always | `maritalStatus` | missing |

The 7 required rules are ERROR: each one blocks processing. The two WARNING rules flag likely data-entry mistakes that a person should review but that shouldn't block the application. 009 uses the "Age must be between 14 and 120" example from the assignment's background. 008 extends the spec's SSN format rule to the spouse. With these two rules, `VALID_WITH_WARNINGS` can happen with real data, not just fake rules in tests. 010 and 011 (added in step 14) are ERROR: without the statuses, 003 and 007 would be skipped with nothing reporting it.

Each rule has exactly one severity, so the upper age bound is its own rule rather than a branch inside 001. The guards keep rules from reporting the same problem twice: a married applicant with no spouse SSN fails 007 and 008 is SKIPPED, and a missing or future DOB fails 001 and 009 is SKIPPED. The sample invalid application still gives exactly 7 failures, since 008 is skipped and 009 passes.

Assumptions to document in DECISIONS.md:
- Spouse SSN format is a separate WARNING rule (008), not part of 007: missing spouse info blocks the application, a mistyped spouse SSN only needs review.
- An age over 120 is a WARNING (009), not an ERROR: the spec only requires "at least 14".
- Territories (PR, GU, etc.) are excluded from the state list.
- Negative counts are out of scope (the spec doesn't list them).

### 1.5 Package layout

```
com.example.fafsa
  api/       ValidationController, ApiExceptionHandler, request-id filter
  model/     ApplicationData + nested records, enums
  engine/    EditRule, RuleEngine, results, Severity, statuses
  service/   ValidationService (wraps the engine; logging and metrics)
  rules/     one @Component per rule, SsnFormat helper
  config/    ClockConfig (time zone), JacksonConfig, RuleProperties + ConfigRuleSettings (enable/severity overrides), HttpProperties
  support/   Echo (safe quoting of values in messages)
```

## 2. Commits

Tiers: **MVP** = commits 1-8 plus docs (11). **STRETCH** = 9 and 10, plus the "next two hours" items in section 4. Do docs before the stretch work. Every cut item below is built as a thin version with a seam (see section 4), so the stretch work adds code instead of rewriting MVP code.

- [x] **1. Scaffold:** Spring Boot project, `.gitignore` (no build output), `/health`, `test` runs green. Also: Maven wrapper, CI (GitHub Actions on PR + push to `main`), Spotless format check, `-Xlint:all -Werror`.
- [x] **2. Request model:** records and enums from 1.1, Jackson config, `POST /api/v1/validate` stub. Tests: deserializes both sample payloads, missing sections become null.
- [x] **3. Engine core:** `EditRule`, result model, `RuleEngine`, overall-status logic. Tests with fake rules: all-pass, error, warning-only, skipped, no short-circuit, stable ordering.
- [x] **4. Field-level rules:** 002, 004, 006. Tests: valid, invalid, null, dashes in SSN, lowercase state, zero income.
- [x] **5. Computed rules:** 001 and 009 (injected `Clock`), and 005. Tests: exactly 14 today, day before the 14th birthday, leap-day DOB, future DOB, exactly 120 vs 121, equal counts.
- [x] **6. Conditional rules:** 003, 007 and 008 with `appliesTo` guards. Tests: skipped when the guard is false, failed vs passed when it applies, 008 skipped when 007 already reports a missing spouse SSN.
- [x] **7. API wiring and errors:** real controller, `@ControllerAdvice` (400 body with request ID), request-id filter. Tests: bad JSON, wrong type, bad date, unknown enum.
- [x] **8. Integration tests:** both sample payloads end to end (valid gives `VALID`, invalid gives 7 failures and `INVALID`), a warning-only application (`VALID_WITH_WARNINGS`), plus edge cases.
- [x] **9. (STRETCH) Batch endpoint:** `POST /api/v1/validate/batch` with a size limit. Tests: mixed results, index mapping, oversize rejected. Throughput note: rules are stateless, so it scales horizontally.
- [x] **10. (STRETCH) Production touches:** structured logging, `ruleSetVersion` in every response, `application.yml` enable/severity overrides. Tests: disabled rule is absent, overridden severity changes overall status.
- [x] **11. Docs:** README (build/run/test, curl examples), DECISIONS.md, honest time spent.
- [x] **12. Transport security:** security headers (HSTS over HTTPS only, no-store, nosniff, CSP), forwarded headers trusted from internal proxies only, `https` profile (TLS 1.2/1.3, PEM, reload on rotation), 1 MB request body limit with 413. Tests: headers on 200/400/413, HSTS only when secure, limit by length and while reading.
- [x] **13. CI hardening:** JaCoCo coverage floor in `verify`, coverage in the PR comment, packaged-jar smoke test, report artifacts, CodeQL, Dependabot.
- [x] **14. Accuracy fixes:** FAFSA-010/011 require dependency and marital status (a missing one no longer skips FAFSA-003/007 silently); age uses a configured time zone (`fafsa.time-zone`); FAFSA-004 reports `income` when both values are negative; `Echo` moved to `support/`; `FafsaApplication` excluded from coverage.

## 3. Open decisions

- [x] Maven or Gradle: **Maven** (wrapper checked in). See DECISIONS.md.
- [x] SSN strictness: **reject** dashes and spaces (exactly 9 ASCII digits). See DECISIONS.md.
- [x] `dateOfBirth` as **`LocalDate`**: a badly formatted date is a 400, not a rule failure. See DECISIONS.md.
- [x] Spouse SSN format: **separate FAFSA-008 (WARNING)**, in the MVP. Age > 120 added as FAFSA-009 (WARNING).
- [x] Rules as **code with YAML overrides** (enable, severity, version). See DECISIONS.md.

## 4. Extension seams (MVP shape vs. next two hours)

| Cut item | MVP (thin version) | Seam built into MVP | Next two hours |
|---|---|---|---|
| Batch endpoint | none | `RuleEngine.validate(app, requestId)` is stateless and takes one application, so batch is `map(engine::validate)`. Response types stay per-application. | `/validate/batch` with size limit and index mapping, parallel execution, per-item results, NDJSON streaming for large files |
| Rule config / toggles | defaults only | The engine asks a `RuleSettings` (`isEnabled(id)`, `severityFor(rule)`) and uses the effective severity for overall status. MVP implementation returns the rule's own severity and `true`. A constant `ruleSetVersion` is already in every response. | Bind `RuleSettings` to `@ConfigurationProperties` / `application.yml`, derive `ruleSetVersion` from the config hash, add a `ConfigDrivenRule` (field, operator, value) implementing `EditRule` next to the coded rules |
| Adding a rule (FAFSA-012+) | 008 and 009 are built this way in the MVP to prove the path | One shared `SsnFormat.isValid()` helper used by 002 and 008. The contract test covers new rules automatically. Rule ids are allocated through 011. | One new `@Component` plus its test, with no engine or controller changes |
| Request id filter | `RequestIds.resolve(header)` helper (use `X-Request-Id` or generate a UUID), called from the controller and the exception handler | All code gets the id through that one helper, never by generating its own | A servlet filter calls the same helper, stores the id in MDC, and logging picks it up with no signature changes |
| Structured logging and metrics | one SLF4J line per request (request id, overall status, failed rule ids), in the service layer, never in rules | Rules stay free of logging. The service wraps the engine and sees the full per-rule results. | Logstash/JSON encoder plus MDC, Micrometer counters tagged by rule id and status, a latency timer |
| Edge-case tests | table-driven `@ParameterizedTest` for each rule, a shared `ApplicationFixtures.valid()` builder with `with...` mutators | A rule contract test over every injected `EditRule`: unique id, non-blank description, never throws on a completely empty `ApplicationData`. New rules get this coverage automatically. | Add rows for leap-day DOB, whitespace, unicode digits, huge counts; property-based tests (jqwik) generating random null combinations |
| `Summary` counts | not built | `Summary.from(List<RuleResult>)` can be added without touching the engine. `results` stays the single source of truth. | Add the record, populate it in the service |

**As built:** the stretch steps (9 and 10) delivered most of the "next two hours" column: the batch endpoint with size limit and index mapping, `application.yml` overrides, the request-id filter with MDC, JSON logs, Micrometer counters and timer, and `Summary`. Still open: parallel batch execution, NDJSON streaming, deriving `ruleSetVersion` from a config hash (it's a configured label), a `ConfigDrivenRule`, and property-based tests.

Contract test and fixtures builder are MVP items (commit 3; the fixtures builder moved up from commit 4 so the rule slices can share it), not stretch: they are cheap and they protect every later rule.

## 5. DECISIONS.md topics

Rules in code vs config; no short-circuit; rule independence and ordering; conflict handling via explicit guards; envelope vs edit split; severity model; statuses (PASSED/FAILED/SKIPPED); Java/Spring choice; build tool; assumptions from 1.4; scaling story; honest time spent.
