# FAFSA Edit Rule Processor

A Spring Boot service that runs FAFSA edit rules against an application and reports per-rule results. See [PLAN.md](PLAN.md) for the design and [DECISIONS.md](DECISIONS.md) for the reasoning behind it.

## Requirements

- JDK 21. Maven isn't needed because the wrapper downloads it.

## Build, test, run

```sh
./mvnw verify            # compile (warnings are errors), test, format check
./mvnw spotless:apply    # fix formatting
./mvnw spring-boot:run   # start on http://localhost:8080
```

On Windows, use `mvnw.cmd` instead of `./mvnw`.

```sh
curl http://localhost:8080/health
# {"status":"UP"}
```
