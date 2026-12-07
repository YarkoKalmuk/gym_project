# Gym Project

A Java 21 and Spring Core module for managing gym trainees, trainers, and training
sessions. `GymFacade` is the application entry point. Services handle business
logic, and Hibernate-backed repositories persist JPA entities in H2. Trainees
and trainers share a many-to-many relationship through the assignment table.

Project conventions and the technology stack are documented in [AGENTS.md](AGENTS.md).

## Run the application

Use JDK 21 and Maven 3.9 or later.

```bash
mvn clean verify
mvn compile exec:java
```

You can also run `com.epam.gym.GymApplication.main` in IntelliJ. The entry point
starts Spring, initializes and validates the database schema, and closes the
context. The default H2 database lives at `./data/gym` relative to the working
directory. Application changes persist across restarts.

To start the REST server, run `com.epam.gym.RestApplication.main` in IntelliJ.
It serves the API on port `8080` by default; set `server.port` in the configured
properties file to change the port. The REST application uses an embedded
Tomcat server and the same persistent database configuration.

## Database configuration

Set `gym.config` to load an external properties file.

```bash
mvn -Dgym.config=file:/absolute/path/application.properties compile exec:java
```

```properties
gym.db.url=jdbc:h2:file:./data/gym
gym.db.username=sa
gym.db.password=
```

The SQL bootstrap creates the tables and seeds the fixed training-type catalog.
A fresh database starts with five training types and empty profile, assignment,
and training tables. The previous module's sample CSV remains available with
the legacy storage test fixtures.

## Facade operations

Register with `createTrainee` or `createTrainer`. Registration returns the
generated username and password. H2 stores a password hash and profile
responses omit passwords.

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
