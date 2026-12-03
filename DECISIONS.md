# Decisions

Each decision gives the choice, the reason, and what would change our minds. Topics still marked *Pending* are filled in by the commit that settles them (see PLAN.md section 2).

## Settled

### Java 21 + Spring Boot 4

- **Choice:** Java 21 (LTS), Spring Boot 4.2.
- **Why Java/Spring:** It matches the team's stack. Records cover the request and result model with no boilerplate. Spring gives us dependency injection over `List<EditRule>`, Jackson, `@ControllerAdvice` and MockMvc out of the box, so the code we write is the rules, not plumbing.
- **Why 4.x and not 3.5:** Spring Boot 3.5's free support has ended, and a new service shouldn't start on an unsupported line. The scaffold first used 3.5 and was moved up before any model code existed, so the switch only touched the POM (starters were renamed to `webmvc` and `webmvc-test`) and one test import. Boot 4 brings Jackson 3 (`tools.jackson.*`), which is what the request model will use.

### Maven (with wrapper)

- **Choice:** Maven over Gradle. `mvnw` / `mvnw.cmd` are checked in, so the only thing needed to build is a JDK 21.
- **Why:** A declarative POM, no build-script logic to review, and every Java reviewer can read it. The build is one module with no custom tasks, so Gradle's flexibility buys nothing here.

### `/health` via Spring Boot Actuator

- **Choice:** Actuator's health endpoint, remapped from `/actuator/health` to `/health` (`management.endpoints.web.base-path: /`). No other actuator endpoints are exposed, and a test enforces that.
- **Why:** A standard health contract (with `UP`/`DOWN` and room for readiness and liveness groups later) instead of a hand-rolled controller.

### Style and lint enforced in CI

- **Choice:** `./mvnw verify` runs compilation with `-Xlint:all -Werror`, the tests, and a Spotless check (google-java-format, unused imports, sorted POM). CI runs it on every pull request and on every push to `main`.
- **Fix locally:** `./mvnw spotless:apply`.

### Request model: nullable records, semantic problems pass through

- **Choice:** Java records with nullable wrapper types (`Integer`, `BigDecimal`, `String`, enums) throughout. A missing section or field deserializes to `null`; nothing is `@NotNull` or bean-validated.
- **Why:** Requirement 3 is to report which rules passed and failed and how to fix them. If deserialization rejected missing data, the applicant would get one generic 400 instead of a per-rule report. So "SSN is `invalid`", "parent income missing" and "state `XX`" all reach the engine and come back as rule failures with HTTP 200.
- **Money** is `BigDecimal`, never `double`, so `1234.56` stays exact.
- **SSN** is a `String`, so `"invalid"` or `"123-45-6789"` reaches FAFSA-002 instead of failing to parse.

### `dateOfBirth` as `LocalDate`

- **Choice:** `LocalDate` (ISO `yyyy-MM-dd`). A date that won't parse, such as `"2003-13-45"` or `"May 15"`, is rejected as a malformed request (400), not reported as a FAFSA-001 failure.
- **Why:** It keeps date parsing in one place, and the age rules work on a real date type. The alternative, a `String` parsed inside the rule, would make every date-based rule re-parse and agree on what to do with garbage. The trade-off is that a bad date costs the applicant the full per-rule report for that request. We accept that because the client controls the date format, unlike content errors.

### Enums accepted case-insensitively

- `"dependent"`, `"DEPENDENT"` and `"Dependent"` are all accepted (`spring.jackson.mapper.accept-case-insensitive-enums`), since the assignment's samples use lowercase. An unrecognized value such as `"divorced"` is a malformed request (400).

## Pending

- Rules in code vs config: lean is coded rules plus YAML enable/severity overrides (commit 10)
- No short-circuit: every rule runs and is reported (commit 3)
- Rule independence and ordering: results come back in stable id order (commit 3)
- Conflict handling via explicit `appliesTo` guards (commit 6)
- Envelope (400) vs edit (200) split: what exactly is a 400 (wrong JSON types, unknown fields, bad date, unknown enum) and the error body (commit 7)
- Severity model and overall status (commit 3): the 7 required rules are ERROR; FAFSA-008 (spouse SSN format) and FAFSA-009 (age > 120) are WARNING, so `VALID_WITH_WARNINGS` can happen with real data
- Rule statuses PASSED / FAILED / SKIPPED (commit 3)
- SSN strictness: lean is to reject dashes (commit 4)
- Rule overlap: guards make sure each problem is reported once (008 is skipped when 007 already fails on a missing spouse SSN; 009 is skipped when 001 already fails on a missing or future DOB) (commits 5 and 6)
- Assumptions: territories excluded, negative counts out of scope (commits 4 and 5)
- Scaling story: stateless rules, horizontal scale, batch (commit 9)
- Honest time spent (commit 11)
