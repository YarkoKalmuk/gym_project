# Gym Project

A Java 21 and Spring Boot module for managing gym trainees, trainers, and training
sessions. `GymApplication` starts the Spring Boot application; `GymFacade` is
the application API. Services handle business logic, and Hibernate-backed
repositories persist JPA entities in H2. Trainees
and trainers share a many-to-many relationship through the assignment table.

Project conventions and the technology stack are documented in [AGENTS.md](AGENTS.md).

## Run the application

Use JDK 21 and Maven 3.9 or later.

```bash
mvn clean verify
mvn spring-boot:run
```

You can also start `com.epam.gym.GymApplication.main` in IntelliJ. The default
`local` profile uses an in-memory H2 database. The REST API is available on port
`8080`.

Choose another environment with `--spring.profiles.active=dev`, `stg`, or `prod`.
Each profile has its own database URL and port defaults:

| Profile | Default database | Port |
| --- | --- | --- |
| `local` | In-memory H2 | `8080` |
| `dev` | `./data/gym-dev` | `8081` |
| `stg` | `./data/gym-stg` | `8082` |
| `prod` | `./data/gym-prod` | `8080` |

Set `GYM_DB_URL`, `GYM_DB_USERNAME`, `GYM_DB_PASSWORD`, and `SERVER_PORT` to
override those defaults. Shared settings such as Actuator exposure are in
`application.properties`; profile-specific database and port settings are in
`application-<profile>.properties`.

Actuator health checks are available at `/actuator/health`; Prometheus metrics
are exposed at `/actuator/prometheus`. Spring Boot's built-in `db` health
indicator checks JDBC connectivity, and the custom `metrics` indicator checks that the Prometheus
registry is wired and can produce a scrape. Custom counters are
`gym.authentication.success` and `gym.profiles.registered` (tagged by role).
They appear in Prometheus format as `gym_authentication_success_total` and
`gym_profiles_registered_total`. Counters appear after their event occurs.
For example, register a profile and log in, then run:

```bash
curl -s http://localhost:8080/actuator/prometheus | grep '^gym_'
```

## REST API

The base URL is `http://localhost:8080/api`. Registration and login are
unauthenticated; all other operations require a JWT bearer token in the
`Authorization: Bearer <token>` header. Registration returns the generated
`username` and `password` plus a `token`; `POST /authentication/login` returns a
new `token` for a username and password. Tokens last 30 minutes. A trainee or
trainer can only act on their own account (other users get `403`). Dates use ISO
`yyyy-MM-dd` format. Each response includes an `X-Transaction-Id` header; the
same ID appears in the request and committed-write logs.

Register a trainee, log in, call a protected route, and log out:

```bash
curl -X POST http://localhost:8080/api/trainees \
  -H 'Content-Type: application/json' \
  -d '{"firstName":"Alex","lastName":"River","dateOfBirth":"2000-01-02","address":"Oak Street"}'

USERNAME='<username from the registration response>'
PASSWORD='<password from the registration response>'
TOKEN=$(curl -s -X POST http://localhost:8080/api/authentication/login \
  -H 'Content-Type: application/json' \
  -d "{\"username\":\"$USERNAME\",\"password\":\"$PASSWORD\"}" | jq -r .token)
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8080/api/trainees/$USERNAME"
curl -X POST -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/authentication/logout
```

Security behaviour:

- Passwords are stored only as salted PBKDF2 hashes (`users.password_hash`); the
  encoder adds a new random salt to every password.
- After 3 failed logins a username is blocked for 5 minutes and login returns
  `429`. A successful login resets the count.
- `POST /authentication/logout` revokes the token, so it is rejected with `401`
  until it would have expired. Lockouts and revoked tokens are kept in memory and
  reset when the application restarts.
- Changing the password (`PUT /authentication/password`) needs `oldPassword` and
  `newPassword` in the body.
- CORS allows `http://localhost:3000` by default. Configure it with
  `gym.cors.allowed-origins`, `gym.cors.allowed-methods`,
  `gym.cors.allowed-headers` and `gym.cors.max-age-seconds`.
- Set `GYM_JWT_SECRET` (at least 32 characters) so tokens survive restarts and work across instances; when
  it is empty a random key is generated at startup. `GYM_JWT_EXPIRATION_MINUTES`
  changes the token lifetime.

The REST routes are:

| Operation | Route |
| --- | --- |
| Register trainee / trainer | `POST /trainees` / `POST /trainers` |
| Login / logout / change password | `POST /authentication/login` / `POST /authentication/logout` / `PUT /authentication/password` |
| Get or update trainee | `GET` or `PUT /trainees/{username}` |
| Delete trainee | `DELETE /trainees/{username}` |
| Get or update trainer | `GET` or `PUT /trainers/{username}` |
| Unassigned trainers / replace trainer list | `GET /trainees/{username}/unassigned-trainers` / `PUT /trainees/{username}/trainers` |
| Trainee or trainer training history | `GET /trainees/{username}/trainings` / `GET /trainers/{username}/trainings` |
| Add training | `POST /trainings` |
| Set active state | `PATCH /trainees/{username}/active` / `PATCH /trainers/{username}/active` |
| Training types | `GET /training-types` |

Training history accepts `periodFrom` and `periodTo`; trainee history also
accepts `trainerName` and `trainingType`, while trainer history accepts
`traineeName`. For writes, JSON fields use camelCase; for example, a training
request contains `traineeUsername`, `trainerUsername`, `trainingName`,
`trainingDate`, and numeric `trainingDuration`. Its type is taken from the
trainer's specialization, as the task's Add Training request has no type field.

Errors use a common JSON shape with `timestamp`, `status`, `error`, `message`,
`path`, and `transactionId`. Error messages are safe summaries and do not
include submitted credentials or personal data. Controller operations carry
Swagger `@Operation` summaries and shared error response documentation.

## Database configuration

The legacy `gym.config` property can point `AppConfig` at an external properties
file. For example:

```bash
mvn spring-boot:run -Dspring-boot.run.arguments=--gym.config=file:/absolute/path/application.properties
```

```properties
gym.db.url=jdbc:h2:file:./data/gym-dev
gym.db.username=sa
gym.db.password=
```

The SQL bootstrap creates the tables and seeds the fixed training-type catalog.
A fresh database starts with five training types and empty profile, assignment,
and training tables. The previous module's sample CSV remains available with
the legacy storage test fixtures.

Profiles use joined inheritance: each trainee or trainer shares its primary key
with its row in `users`. Hibernate uses sequences for entity IDs, and HikariCP
provides a JDBC connection pool.

### Migrating an existing database

Databases created before joined inheritance must be migrated before startup.
Stop the application and **back up the entire database first**. H2 commits DDL
automatically, so if migration fails, restore the backup before retrying.
After running a Maven build to download the H2 dependency, run this once for the
database being migrated (replace the URL and credentials to match that database):

```bash
java -cp "$HOME/.m2/repository/com/h2database/h2/2.3.232/h2-2.3.232.jar" \
  org.h2.tools.RunScript -url 'jdbc:h2:file:./data/gym-dev' -user sa \
  -script src/main/resources/db/migrate_to_joined_inheritance.sql
```

This example uses the `dev` profile's `./data/gym-dev` database. The migration
preserves accounts, assignments, and trainings, but profile IDs change to their
corresponding user IDs. Any external references to the old profile IDs must be
updated separately. It rejects databases where a user has both roles or has no
profile; resolve those records before migrating. For a fresh database, no
migration is needed.

## Facade operations

Register with `createTrainee` or `createTrainer`. Registration returns the
generated username and password as `Credentials`. Controllers and the facade
share request and response DTOs in `com.epam.gym.model.dto` rather than JPA
entities. Services map DTOs to and from persistence entities. H2 stores a
password hash and profile responses omit passwords.

Pass `new Credentials(username, password)` to protected operations.
`matchesTrainee` and `matchesTrainer` verify credentials for the requested role.
Profile lookup, updates, password changes, activation, deletion, and training
history use the authenticated profile's username. An inactive account can
authenticate to reactivate. Requesting the current active state again fails.

`addTraining` takes both participant usernames and requires credentials for one
of them. Training history accepts optional inclusive date bounds and a
case-insensitive counterpart name filter. Trainee history also accepts a
training-type filter.

`findUnassignedTrainers` returns active trainers available to the authenticated
trainee. `replaceTraineeTrainers` takes the complete list of trainer usernames.
An empty list clears assignments and preserves training history.

## Logging

The application uses Java Util Logging. Successful writes are logged after
commit. Authentication failures produce a warning, training queries and
registration retries have diagnostic messages at `FINE`, and startup failures
are logged at `SEVERE`. Hibernate JDBC error logs retain the vendor error code
and SQL state. Detailed JDBC exception messages can include submitted values
and are filtered from the logs.

## Tests

Run `mvn test` for unit tests. Run `mvn clean verify` for the full build,
including the Failsafe integration suite and the JaCoCo gate requiring at least
80% production line coverage from unit tests alone. Most integration tests use
isolated in-memory H2 databases. The restart test uses a temporary file database.

- Unit coverage report at `target/site/jacoco-unit/index.html`
- Integration coverage report at `target/site/jacoco-it/index.html`
