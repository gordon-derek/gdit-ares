# Decisions

Design decisions, trade-offs and assumptions. The first section answers the assignment's "intentionally open questions" directly; the rest covers the API contract, assumptions about the rules, and platform choices. PLAN.md has the build order and the extension points.

## The open questions

### Rule representation: rules in code, switches in configuration

- **Choice:** Each rule is a small Java class implementing `EditRule` (`id`, `description`, `severity`, an `appliesTo` guard, and `evaluate` returning an optional `Violation`). Rules are Spring components; the engine receives them all by injection. Configuration (`fafsa.rules.*` in `application.yml`) can switch any rule off, change its severity, and relabel the rule set, without a code change.
- **Why:**
  - **The logic is the risky part, so it gets types and tests.** Rules like "age in full years on today's date", "parent income only for dependents" or "which spouse fields are missing" are easy to express and unit-test in Java, and hard to express correctly in a config DSL. Each rule has its own table-driven test.
  - **The changes that happen mid-year are mostly switches.** "Turn this edit off while policy decides", "downgrade it to a warning" and "relabel the rule set" are exactly what `fafsa.rules.overrides` covers, with no deploy of new code.
  - **A DSL or database costs more than it saves at 11 rules.** It needs its own validation, versioning, tooling and tests before it is safer than code. If the rule count grew to hundreds and policy staff needed to author simple field checks, the next step is a `ConfigDrivenRule` (field, operator, value) that implements `EditRule` next to the coded rules. The engine would not change.
- **Trade-off:** A new rule or a changed condition is a code change and a deploy. In return it is reviewed, tested and versioned like any other code.

### Rule priority and ordering: none needed, results in id order

- Rules are independent: no rule reads another rule's result, and each only reads the application. So execution order cannot change any outcome.
- The engine still runs and reports rules in id order (`FAFSA-001` … `FAFSA-011`), so responses are stable and diffable, and a test pins this.
- The engine rejects duplicate rule ids at startup.

### Error handling: collect everything, never stop at the first failure

- **Rule failures:** Every enabled rule runs on every application. An applicant fixing a form wants the whole list in one round trip, and a test proves a failing rule does not stop later ones.
- **Missing data inside rules:** Rules must handle any missing (null) section or field without throwing. A contract test runs every registered rule against several sparse applications, so a new rule gets this check without anyone writing a test for it.
- **A rule throwing anyway:** That is a bug, not a validation result. It surfaces as a 500 with the request id instead of being disguised as a FAILED rule.
- **Envelope vs. content:** See [API contract](#api-contract-what-is-a-400-and-what-is-a-200) below. Only unreadable requests are errors; everything about the content is a rule result in a 200.

### Rule conflicts: guards make overlaps explicit

- The 7 required rules can't contradict each other: none requires something another forbids. The real risk is **overlap**, where two rules report the same underlying problem twice.
- Overlaps are resolved with explicit `appliesTo` guards, never with ordering tricks:
  - **FAFSA-008 vs FAFSA-007:** FAFSA-008 (spouse SSN format) only applies when a spouse SSN is present. A missing spouse SSN is FAFSA-007's ERROR, reported once.
  - **FAFSA-009 vs FAFSA-001:** FAFSA-009 (age over 120) only applies when the date of birth is present and not in the future. Missing or future dates are FAFSA-001's.
  - **FAFSA-004 vs FAFSA-003:** FAFSA-004 (no negative income) passes missing amounts. Presence is FAFSA-003's job.
  - **FAFSA-010/011 vs FAFSA-003/007:** a missing status makes the conditional rule SKIPPED, and FAFSA-010 or FAFSA-011 reports it as an ERROR. The gap is reported once, by the rule that owns it.
- A rule whose guard is false is reported as **SKIPPED**, not PASSED. "We didn't check this" and "we checked and it's fine" are different answers.
- If two rules ever did contradict, that would be a policy bug. The fix is to change one rule's condition, not to have the engine pick a winner.

### Performance: stateless, linear, horizontally scalable

- **Per application:** Validating one application is a handful of field checks: linear in the number of rules, with no I/O, no shared state and no locks. One `RuleEngine` instance serves all requests concurrently.
- **Scaling out:** Instances share nothing, so throughput scales by adding instances behind a load balancer.
- **Batch:** `/api/v1/validate/batch` takes up to `fafsa.batch.max-size` applications (default 1000) per call, which saves per-request HTTP overhead for bulk loads. Items are currently validated one after another on the request thread. At this rule cost that is unlikely to be the bottleneck, but **we have not benchmarked it**.
- **Next steps, in order:**
  - Measure, using the `fafsa.validation.duration` timer already emitted.
  - Run batch items on a bounded executor.
  - For files larger than one request, stream NDJSON in and out, or move to a queue consumer that uses the same `RuleEngine`.

### Extensibility: adding a rule is one class and one test

1. Create a `@Component` class in `rules/` implementing `EditRule`, with the next free id (`FAFSA-012`).
2. Put any condition in `appliesTo`, and return a `Violation(field, message, howToFix)` from `evaluate`.
3. Add a table-driven unit test next to the others.

Nothing else changes. The engine, controller, response format and metrics pick the rule up automatically, and the contract test checks it against sparse data.

### Severity levels: ERROR blocks, WARNING asks for review

- **ERROR:** The application can't be processed as submitted. All 7 required rules are ERROR, and so are FAFSA-010 and FAFSA-011 (missing dependency or marital status): without them the application can't be routed through the conditional rules.
- **WARNING:** Probably a data-entry mistake a person should look at, but processing can continue:
  - **FAFSA-008:** The spouse SSN format. The spec only requires spouse info to be present.
  - **FAFSA-009:** An age over 120, taken from the assignment's own "between 14 and 120" example. The spec only requires "at least 14".
- **Overall status:**
  - `INVALID` if any ERROR rule failed.
  - `VALID_WITH_WARNINGS` if only WARNING rules failed.
  - `VALID` otherwise.
  - Configuration can override a rule's severity, and the overall status uses the overridden value.
- **Why two levels and not more:** Each level has to change what the caller does. Two levels map to "fix and resubmit" and "process but review". An INFO level would never change the outcome, so it was left out.

## API contract: what is a 400 and what is a 200

- **200, with per-rule results:** Anything about the content. A wrong SSN, a negative income, state `XX`, missing sections, an empty `{}`. Rule failures are this endpoint's normal output, not an error.
- **400 `MALFORMED_REQUEST`:** The request itself can't be read as an application, so there is nothing to apply rules to:
  - JSON that won't parse, or no body.
  - The wrong JSON type for a field. `"ssn": 123456789`, `"numberInHousehold": "4"` and `"numberInCollege": 2.5` are all rejected. Jackson's silent type coercion is turned off, because quietly turning a number into an SSN string would validate different data than the client sent.
  - A date that isn't `YYYY-MM-DD`.
  - An enum value that isn't recognized (the error lists the accepted values).

  `details` names the JSON path, for example `studentInfo.dateOfBirth: not a valid date (expected YYYY-MM-DD)`. Dates aren't echoed back; other values are, cut to 32 characters, and SSNs never are.
- **Other errors:** 413 for a body over the size limit, 415 for a non-JSON content type, 405 for the wrong method, 404 for an unknown path, 500 for bugs. The batch endpoint adds 400 `INVALID_BATCH` and `BATCH_TOO_LARGE`. Every error uses the same `ApiError {requestId, code, message, details}` shape.
- **Request ids:** A caller's `X-Request-Id` is reused if it is short and log-safe; otherwise a UUID is generated. The id is returned in the response header and body, including error bodies, and appears in every log line for the request. Batch items get `<requestId>-<index>`.
- **Unknown JSON fields are ignored.** This keeps clients working when they send fields from a newer form version. The cost is that a misspelled field reads as missing, but a missing required field still fails its rule visibly.

## Transport security

The service carries names, SSNs and dates of birth, so it assumes a hostile network and treats HTTPS as mandatory in any real deployment.

- **Where TLS ends:** Normally at a load balancer or ingress in front of the service, which owns the certificates.
  - `server.forward-headers-strategy: native` makes Tomcat honor that proxy's `X-Forwarded-Proto` and `X-Forwarded-For`.
  - Tomcat only does so for requests from internal (private-network) addresses, so a client on the internet can't claim it used HTTPS.
- **Serving HTTPS directly:** For deployments without a proxy, the `https` profile does it from PEM files (`TLS_CERT_FILE`, `TLS_KEY_FILE`):
  - TLS 1.3 and 1.2 only; 1.0 and 1.1 are deprecated by RFC 8996.
  - HTTP/2 is enabled.
  - Certificates reload when the files change, so rotation needs no restart.
  - There is deliberately no plain-HTTP port and no redirect. A redirect would mean the client had already sent the application unencrypted, so the client should fail instead.
- **Response headers:** Set on every response, including errors and 413s:
  - `Strict-Transport-Security` (one year, subdomains), only when the request arrived over HTTPS, as RFC 6797 requires.
  - `Cache-Control: no-store`, so no cache keeps a person's results.
  - `X-Content-Type-Options: nosniff`, a deny-all `Content-Security-Policy` and `Referrer-Policy: no-referrer`, since responses are data, never pages.
- **Request size:** Bodies over `fafsa.http.max-request-size` (default 1 MB) get 413 `PAYLOAD_TOO_LARGE`.
  - A full 1000-application batch is about 315 KB, so the limit never gets in the way of legitimate use.
  - Without the limit, Tomcat would read and parse JSON bodies of any size.
  - A declared `Content-Length` over the limit is refused before reading. A chunked body is cut off once it passes the limit while being read.
- **Not added: Spring Security.** There's no authentication in the assignment, and adding Spring Security just for headers brings defaults that would need undoing. A real deployment would add OAuth2 resource-server authentication at this point, and the header filter would move into Spring Security's header config.
- **Checked by hand:** The real server was started with a self-signed certificate:
  - TLS 1.3 connected; a client capped at TLS 1.1 failed the handshake.
  - Plain HTTP to the TLS port got no data.
  - HSTS was present.
  - Chunked and declared-length 2 MB bodies got 413.

  HTTP/2 itself wasn't verified, because the local curl lacks HTTP/2 support.

## Known gaps

Found while testing the running service and left out on purpose; each is small to add.

- **400s report one field at a time:** Jackson stops reading at the first malformed field, so a 400 names one field. Rule failures are different: in a 200 response, every rule's problem is reported at once.
- **Oversized headers:** A request whose headers exceed Tomcat's limit, such as a 10 KB `X-Request-Id`, is rejected by Tomcat before the app runs. It gets Tomcat's plain 400, without a request id.
- **Unchecked edge cases:** A household of 0 and negative counts aren't flagged (see FAFSA-005 below).

## Assumptions about the rules

| Rule | Assumption |
|---|---|
| FAFSA-001 age | Age is counted in full years on today's date in the configured `fafsa.time-zone` (default `America/New_York`, via the injected `Clock`), so the answer doesn't depend on where the server runs: on the 14th birthday the student is 14. A leap-day birthday turns over on March 1 in non-leap years. A future date gets its own message. A missing DOB fails this rule. |
| FAFSA-002 SSN | Exactly 9 ASCII digits. Dashes and spaces are **rejected, not normalized**, so what passes is already canonical. The message tells the user to drop the dashes. SSN values are never echoed back or logged. |
| FAFSA-003 parent income | Required only when `dependencyStatus` is `dependent`. 0 counts as reported. |
| FAFSA-004 income | Zero is allowed; missing amounts pass here. |
| FAFSA-005 household | Equal counts pass. Skipped if either count is missing, since the spec doesn't require the counts. Negative counts are not checked (not in the spec). |
| FAFSA-006 state | The 50 states plus DC. Territories (PR, GU, VI, AS, MP) and military codes (AA, AE, AP) are rejected. Matching is case-insensitive (`ca` passes, as enums do), with no trimming. |
| FAFSA-007 spouse | Required only when married. First name, last name and SSN must all be present, and the message names what's missing. SSN *format* is FAFSA-008's concern. |
| Missing statuses | The spec doesn't list `dependencyStatus` or `maritalStatus` as required, but without them FAFSA-003 and FAFSA-007 are skipped, so leaving one out would dodge those checks. FAFSA-010 and FAFSA-011 (ERROR) require them. |
| Violation `field` | Always a single JSON path, so a client can highlight one form field. When two fields of one object are at fault together (FAFSA-004 with both incomes negative), it names the object (`income`). FAFSA-005 names `household.numberInCollege`, the count the applicant is most likely to correct. |

## Platform choices

### Java 21 + Spring Boot 4

- **Choice:** Java 21 (LTS) and Spring Boot 4.2.
- **Why Java and Spring:** They match the team's stack. Records cover the request and result model with no boilerplate. Spring gives us dependency injection over `List<EditRule>`, Jackson, `@ControllerAdvice` and MockMvc out of the box.
- **Why 4.x and not 3.5:** Spring Boot 3.5's free support has ended, so a new service shouldn't start on it. The scaffold began on 3.5 and moved up before any model code existed, so the switch only touched the POM and one test import.

### Maven, with the wrapper checked in

`mvnw` downloads Maven itself, so the only prerequisite is a JDK 21. The build is a single module with no custom tasks, so Gradle's flexibility would buy nothing.

### Request model: nullable records

- Every field is a nullable wrapper type (`Integer`, `BigDecimal`, `String`, enums), so missing data reaches the rules instead of failing deserialization.
- Money is `BigDecimal`, never `double`.
- The SSN is a `String`, so a badly formatted one reaches FAFSA-002.
- `dateOfBirth` is a `LocalDate`, which keeps date parsing in one place. The cost is that an unparseable date is a 400 and that request gets no per-rule report. That's acceptable because the client controls the date format.

### Production touches

- **Configuration:**
  - `fafsa.rules.overrides[<id>].enabled|severity` and `fafsa.rules.version`.
  - An override naming an unknown rule id stops startup, so a typo can't silently do nothing.
  - A disabled rule is left out of results entirely, rather than reported as SKIPPED.
- **Logging:**
  - One summary line per request: status, failed rule ids and rule-set version, never applicant data. It's written in the service layer, so rules stay free of side effects.
  - Each rejected (4xx) request gets one line with only its status and code.
  - The request id is on every log line.
  - The `prod` profile writes JSON (ECS) logs.
- **Metrics:** Available at `/metrics/...`:
  - `fafsa.validations{status}`
  - `fafsa.rule.results{rule,status}`: a rule whose failure rate jumps after a change shows up here.
  - `fafsa.validation.duration`
- **Health:** `/health`. Only `/health` and `/metrics` are exposed.
- **CI:** Every PR and push to `main` runs `./mvnw verify`:
  - compile with warnings as errors;
  - the tests;
  - a JaCoCo coverage floor (90% of lines, 85% of branches; currently about 97% and 90%);
  - a google-java-format check.

  It then starts the packaged jar and smoke-tests it over real HTTP. One PR comment, updated on every run, shows test results and coverage by package. The full reports are uploaded as artifacts. CodeQL scans for security issues on PRs, on pushes to `main` and weekly, and Dependabot opens weekly update PRs for Maven dependencies and GitHub Actions.

### Testing strategy

- **Rule tests:** Each rule has a table-driven unit test, with no Spring, built from a shared `ApplicationFixtures.valid()` builder. Each test changes only the field it's about, so the reason a rule fails is visible in the test itself.
- **Engine tests:** These use fake rules for every status path, ordering, no short-circuiting, duplicate ids, and settings overrides.
- **Contract test:** Runs over every registered rule.
- **HTTP tests:** Cover the 200/400/404/405/413/415 contract, request ids, security headers (HSTS only over HTTPS), batch limits and configuration overrides. MockMvc can't send a chunked body, so the size limit while reading has its own filter unit test and was also checked against the real server.
- **End-to-end tests:** Run both assignment samples with the clock pinned to a fixed date. The invalid sample fails exactly FAFSA-001 to FAFSA-007.
- **Manual testing:** The [Bruno collection](bruno/) runs every endpoint and error code against a running service, with tests on each response.

## How this was built (AI usage)

- **Who decided what:** I wrote the plan (PLAN.md) with an AI assistant, then built it with Claude Code. I made the design calls at checkpoints: Boot 4 over 3.5, adding the two WARNING rules so severity carries real weight, keeping CI's summary inline, one commit per plan step, and which review findings to fix.
- **Who wrote what:**
  - The engine, API and integration code were written in the main Claude Code session.
  - The first nine rules were written by three parallel sub-agents from exact specifications (messages, guards, test cases).
  - A separate QA agent then checked the running service against the assignment's criteria.
  - After reviewing the finished service against the assignment, I had Claude Code add transport security, CI hardening and the accuracy fixes (FAFSA-010/011, the age time zone, the FAFSA-004 field path), plus the Bruno collection.
- **Git history:** Each commit is one plan step or one self-contained fix, and passes the tests on its own. Every change went through a PR and merged only with CI and CodeQL green.

## Time spent

About **1 hour** of my own time for the core submission, and **2 to 2.5 hours** in total once I kept going:

- **Planning:** about 15 minutes writing PLAN.md with an AI assistant.
- **Review and testing:** about 30 minutes reading PRs, checking results and testing the service.
- **Directing:** the rest of the first hour, in short prompts and decisions at checkpoints.
- **Going further:** another 1 to 1.5 hours on the Bruno collection and deeper testing of the running service.

Claude Code did the implementation in sessions on Dec 2 and Dec 9, mostly without me watching (see "How this was built" above).
