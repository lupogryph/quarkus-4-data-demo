# Copilot instructions

Quarkus 4.0.1 demo (Java 25, Maven wrapper) showcasing `quarkus-data-hibernate` (experimental) with an embedded PostgreSQL (`quarkus-embedded-postgresql`) and Quarkus REST. Single module, package `ch.lupogryph`.

## Commands

- Dev mode (live reload, Dev UI at http://localhost:8080/q/dev/): `./mvnw quarkus:dev`
- Build + unit tests: `./mvnw package`
- All tests: `./mvnw test`
- Single test class / method: `./mvnw test -Dtest=GreetingResourceTest` / `./mvnw test -Dtest=GreetingResourceTest#testHelloEndpoint`
- Integration tests (`*IT`, skipped by default via `skipITs=true`): `./mvnw verify -DskipITs=false`
- Native: `./mvnw package -Dnative` (add `-Dquarkus.native.container-build=true` without GraalVM)
- No linter is configured.

## Architecture

- Persistence uses the Quarkus Data Hibernate API, not Panache: entities extend `ManagedEntity` (provides a `Long` id and active-record methods like `persist()`). Queries go through the generated metamodel, e.g. `MyEntity_.managed().listAll()`. To define your own id, extend `WithId` instead.
- The database is an embedded Postgres started by the extension; no external DB setup is needed.
- `src/main/resources/data.sql` is run in dev and test; its inserts are commented out by default.
- REST endpoints are plain Jakarta REST resources (see `GreetingResource` at `/hello`); tests use RestAssured with `@QuarkusTest`, and ITs run against the packaged app.
