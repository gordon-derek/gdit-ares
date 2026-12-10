# FAFSA Edit Rule Processor

A Spring Boot service that applies FAFSA edit rules to an application and reports, for every rule, whether it passed, failed or didn't apply. Each failure says which field is wrong, what's wrong with it, and how to fix it.

- [DECISIONS.md](DECISIONS.md): design decisions, trade-offs and assumptions. It answers the assignment's open questions.
- [PLAN.md](PLAN.md): the plan the service was built from, commit by commit.

## Requirements

JDK 21. Nothing else: the Maven wrapper downloads Maven itself. On Windows use `mvnw.cmd` wherever this README says `./mvnw`.

## Build, test, run

```sh
./mvnw verify            # compile (warnings are errors), run all tests, check coverage and formatting
./mvnw spring-boot:run   # start on http://localhost:8080
```

Or build once and run the jar:

```sh
./mvnw package -DskipTests
java -jar target/fafsa-edit-rules-0.1.0-SNAPSHOT.jar
```

Other useful commands:

```sh
./mvnw test -Dtest=StudentAgeRuleTest   # one test class
./mvnw spotless:apply                   # fix formatting
```

## Using the API

All examples assume the service is on `localhost:8080`. The assignment's two sample applications are in [src/test/resources/samples/](src/test/resources/samples/).

### Validate one application

```sh
curl -s localhost:8080/api/v1/validate \
  -H 'Content-Type: application/json' \
  -d @src/test/resources/samples/invalid-application.json
```

The response is always 200 once the body parses, however many rules fail. Abridged:

```json
{
  "requestId": "3f1c9a2e-5b7d-4c1e-9a0f-2d8e6b4c7a11",
  "ruleSetVersion": "2027-28.1",
  "status": "INVALID",
  "summary": { "passed": 3, "failed": 7, "skipped": 1, "errors": 7, "warnings": 0 },
  "results": [
    {
      "ruleId": "FAFSA-001",
      "description": "Student must be at least 14 years old",
      "severity": "ERROR",
      "status": "FAILED",
      "violation": {
        "field": "studentInfo.dateOfBirth",
        "message": "Student is 11 years old; the minimum age is 14.",
        "howToFix": "Check the date of birth; the student must be at least 14 years old."
      }
    },
    {
      "ruleId": "FAFSA-002",
      "description": "Student SSN must be exactly 9 digits",
      "severity": "ERROR",
      "status": "FAILED",
      "violation": {
        "field": "studentInfo.ssn",
        "message": "Student SSN must be exactly 9 digits.",
        "howToFix": "Enter the student's 9-digit SSN without dashes or spaces, e.g. 123456789."
      }
    },
    "... FAFSA-003 to FAFSA-007 FAILED in the same shape ...",
    {
      "ruleId": "FAFSA-008",
      "description": "Spouse SSN should be exactly 9 digits",
      "severity": "WARNING",
      "status": "SKIPPED",
      "violation": null
    },
    {
      "ruleId": "FAFSA-009",
      "description": "Student age should not exceed 120 years",
      "severity": "WARNING",
      "status": "PASSED",
      "violation": null
    },
    "... FAFSA-010 and FAFSA-011 PASSED (both statuses are given) ..."
  ]
}
```

- **`status`:**
  - `INVALID` if any ERROR rule failed.
  - `VALID_WITH_WARNINGS` if only WARNING rules failed.
  - `VALID` otherwise.
- **`results`:** One entry per rule, in id order. Each has a `status`: `PASSED`, `FAILED`, or `SKIPPED` (the rule doesn't apply, e.g. spouse rules for a single student). `violation` is set only when `status` is `FAILED`.
- **`requestId`:** Your `X-Request-Id` header if you sent one, otherwise generated. It's also returned as a response header.
- **`ruleSetVersion`:** Identifies the rule configuration that produced the result.

### Validate a batch

```sh
curl -s localhost:8080/api/v1/validate/batch \
  -H 'Content-Type: application/json' \
  -d "{\"applications\": [$(cat src/test/resources/samples/valid-application.json), $(cat src/test/resources/samples/invalid-application.json)]}"
```

- **Response:** `{requestId, statusCounts, items: [{index, result}, ...]}`, with `result` in the same shape as above. Items are in submission order, and item `i` has request id `<requestId>-i`.
- **Limit:** At most `fafsa.batch.max-size` applications per call (default 1000).

### Errors

A request that can't be read as an application gets a 400 naming the problem:

```sh
curl -s localhost:8080/api/v1/validate -H 'Content-Type: application/json' \
  -d '{"studentInfo": {"dateOfBirth": "2003-13-45"}, "maritalStatus": "divorced"}'
```

```json
{
  "requestId": "8b2d4e6f-1a3c-4e5b-9d7f-0c2a4e6b8d10",
  "code": "MALFORMED_REQUEST",
  "message": "Request body is not a well-formed application.",
  "details": ["studentInfo.dateOfBirth: not a valid date (expected YYYY-MM-DD)"]
}
```

- **400:** Malformed JSON, a field with the wrong JSON type (e.g. `"ssn": 123456789`), a date not in `YYYY-MM-DD` form, or an unknown enum value. Parsing stops at the first such problem, so `details` names one field at a time; here the bad `maritalStatus` would be reported once the date is fixed.
- **413:** The body is over `fafsa.http.max-request-size` (1 MB by default; a full 1000-application batch is about 315 KB).
- **415:** The body isn't sent as JSON.
- **405:** The wrong HTTP method.
- **404:** An unknown path.
- **Batch only, 400:** `INVALID_BATCH` for a missing, empty or null-containing `applications` array, and `BATCH_TOO_LARGE` over the size limit.

Content problems (bad SSN, negative income, missing sections) are never errors; they're rule failures in a 200.

### Health and metrics

```sh
curl -s localhost:8080/health                       # "status":"UP"
curl -s localhost:8080/metrics/fafsa.validations    # count by overall status
curl -s localhost:8080/metrics/fafsa.rule.results   # count by rule and status
```

### Bruno collection

[bruno/](bruno/) has a [Bruno](https://www.usebruno.com/) collection covering every endpoint: the two samples, a warnings-only application, missing statuses, each error code (400, 404, 405, 413, 415), batch limits and the metrics. Every request has tests, and collection-level tests check the security headers and `X-Request-Id` on every response.

Start the service, open the `bruno` folder in Bruno and run the collection. It targets `http://localhost:8080` with no environment selected; the **Local** collection environment can override `baseUrl`. Run it top to bottom: the metrics requests expect validations to have run first.

## The rules

| Id | Severity | Checks | Applies when |
|---|---|---|---|
| FAFSA-001 | ERROR | Student is at least 14 (DOB required, not in the future) | always |
| FAFSA-002 | ERROR | Student SSN is exactly 9 digits | always |
| FAFSA-003 | ERROR | Parent income is reported | dependent |
| FAFSA-004 | ERROR | Student and parent income are not negative | always |
| FAFSA-005 | ERROR | Number in college does not exceed number in household | both counts given |
| FAFSA-006 | ERROR | State of residence is one of the 50 states or DC | always |
| FAFSA-007 | ERROR | Spouse first name, last name and SSN are given | married |
| FAFSA-008 | WARNING | Spouse SSN is exactly 9 digits | married, spouse SSN given |
| FAFSA-009 | WARNING | Student is not older than 120 | DOB given and not in the future |
| FAFSA-010 | ERROR | Dependency status is given | always |
| FAFSA-011 | ERROR | Marital status is given | always |

FAFSA-001 to FAFSA-007 are the assignment's required rules. FAFSA-008 and FAFSA-009 flag likely data-entry mistakes without blocking the application. FAFSA-010 and FAFSA-011 make sure the statuses that switch on FAFSA-003 and FAFSA-007 are present, so leaving one out can't skip those checks silently. See DECISIONS.md.

## Configuration

Rules can be switched off or have their severity changed without a code change, in `application.yml` or as startup arguments:

```sh
java -jar target/fafsa-edit-rules-0.1.0-SNAPSHOT.jar \
  --fafsa.rules.version=2027-28.2 \
  --fafsa.rules.overrides[FAFSA-009].enabled=false \
  --fafsa.rules.overrides[FAFSA-005].severity=WARNING
```

| Property | Default | Meaning |
|---|---|---|
| `fafsa.rules.version` | `2027-28.1` | Label returned as `ruleSetVersion` in every response |
| `fafsa.rules.overrides[<id>].enabled` | `true` | `false` stops the rule running; it's left out of results |
| `fafsa.rules.overrides[<id>].severity` | the rule's own | `ERROR` or `WARNING` |
| `fafsa.batch.max-size` | `1000` | Most applications accepted per batch call |
| `fafsa.http.max-request-size` | `1MB` | Largest request body; bigger ones get 413 |
| `fafsa.time-zone` | `America/New_York` | Time zone for "today" when computing a student's age |

An override that names a rule id that doesn't exist stops startup. Run with `--spring.profiles.active=prod` for JSON log lines.

## HTTPS

In a deployment, TLS normally ends at a load balancer or ingress. The service trusts that proxy's `X-Forwarded-Proto` only from private-network addresses, and sends HSTS when the original request was HTTPS. Every response is also marked `no-store` and `nosniff`.

To serve HTTPS directly, use the `https` profile with PEM files. It uses TLS 1.2/1.3 only, on port 8443, with no plain-HTTP port. For a local try-out with a self-signed certificate:

```sh
openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes -days 30 \
  -subj "/CN=localhost" -addext "subjectAltName=DNS:localhost" -keyout key.pem -out cert.pem
TLS_CERT_FILE=file:cert.pem TLS_KEY_FILE=file:key.pem \
  java -jar target/fafsa-edit-rules-0.1.0-SNAPSHOT.jar --spring.profiles.active=https
curl --cacert cert.pem https://localhost:8443/health
```

## Continuous integration

Every pull request and push to `main` gets:
- `./mvnw verify`, which runs the following and fails the build if any of them fail:
  - lint (compiler warnings are errors);
  - the tests;
  - a coverage floor of 90% of lines and 85% of branches;
  - a formatting check.
- A smoke test of the packaged jar over real HTTP.
- One PR comment, updated on each run, with test results and coverage by package. The full HTML reports are attached to the run as artifacts.

CodeQL security scanning runs on PRs, on pushes to `main` and weekly. Dependabot proposes dependency and Actions updates weekly.

## Adding a rule

1. Add a class to [rules/](src/main/java/com/example/fafsa/rules/) that implements `EditRule` and is annotated `@Component`, with the next id (`FAFSA-012`). Put any condition in `appliesTo`, and return a `Violation(field, message, howToFix)` from `evaluate`. [ParentIncomeRule.java](src/main/java/com/example/fafsa/rules/ParentIncomeRule.java) is a short example of a conditional rule.
2. Add a unit test next to the others. [ApplicationFixtures.valid()](src/test/java/com/example/fafsa/ApplicationFixtures.java) gives a valid application; change only the fields the rule is about.

That's all. The engine, the API, metrics and the rule contract test pick the new rule up automatically.

## Project layout

```
src/main/java/com/example/fafsa/
  api/       HTTP endpoints, request ids, error responses
  service/   runs the engine, logs and records metrics
  engine/    EditRule contract, RuleEngine, result model, RuleSettings
  rules/     one class per edit rule
  model/     the application request (records)
  config/    rule and HTTP configuration, Jackson strictness, Clock
  support/   small helpers shared across packages (Echo)
```
