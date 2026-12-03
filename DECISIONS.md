# Decisions

Each decision gives the choice, the reason, and what would change our minds. Topics still marked *Pending* are filled in by the commit that settles them (see PLAN.md section 2).

## Settled

### Java 21 + Spring Boot 3.5

- **Choice:** Java 21 (LTS), Spring Boot 3.5.x.
- **Why:** Records cover the request and result model with no boilerplate. Spring gives us dependency injection over `List<EditRule>`, Jackson, `@ControllerAdvice` and MockMvc out of the box, so the code we write is the rules, not plumbing.
- **Note:** start.spring.io now generates Boot 4.x only. We pin the last 3.x line because the plan targets Boot 3. Moving to Boot 4 is a contained upgrade: Jackson 3 package names and test auto-configure imports change. Nothing in the design depends on the 3.x line.

### Maven (with wrapper)

- **Choice:** Maven over Gradle. `mvnw` / `mvnw.cmd` are checked in, so the only thing needed to build is a JDK 21.
- **Why:** A declarative POM, no build-script logic to review, and every Java reviewer can read it. The build is one module with no custom tasks, so Gradle's flexibility buys nothing here.

### `/health` via Spring Boot Actuator

- **Choice:** Actuator's health endpoint, remapped from `/actuator/health` to `/health` (`management.endpoints.web.base-path: /`). No other actuator endpoints are exposed, and a test enforces that.
- **Why:** A standard health contract (with `UP`/`DOWN` and room for readiness and liveness groups later) instead of a hand-rolled controller.

### Style and lint enforced in CI

- **Choice:** `./mvnw verify` runs compilation with `-Xlint:all -Werror`, the tests, and a Spotless check (google-java-format, unused imports, sorted POM). CI runs it on every pull request and on every push to `main`.
- **Fix locally:** `./mvnw spotless:apply`.

## Pending

- Rules in code vs config: lean is coded rules plus YAML enable/severity overrides (commit 10)
- No short-circuit: every rule runs and is reported (commit 3)
- Rule independence and ordering: results come back in stable id order (commit 3)
- Conflict handling via explicit `appliesTo` guards (commit 6)
- Envelope (400) vs edit (200) split (commits 2 and 7)
- Severity model and overall status (commit 3)
- Rule statuses PASSED / FAILED / SKIPPED (commit 3)
- SSN strictness: lean is to reject dashes (commit 4)
- `dateOfBirth` as `LocalDate` (commit 2)
- Spouse SSN: fold into 007 or reserve FAFSA-008 (commit 6)
- Assumptions: territories excluded, negative counts out of scope (commits 4 and 5)
- Scaling story: stateless rules, horizontal scale, batch (commit 9)
- Honest time spent (commit 11)
