# Gym Project

A Java 21 and Spring Core module for managing gym trainees, trainers, and training
sessions. `GymFacade` is the application entry point. Services handle business
logic, and Hibernate-backed DAOs persist records in H2.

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

Trainer and trainee profiles have their own primary keys and each references a
user account. For compatibility with the existing facade, the Java
`getUserId()` method on a profile returns its profile ID. Use those profile
IDs when passing participants to the current training API. Registration
returns generated credentials, the database stores password hashes, and profile
lookups omit credentials.

## Tests

`mvn clean verify` runs the unit and database integration tests. Database tests
use an isolated in-memory H2 database per Spring context. Read the JaCoCo report
at `target/site/jacoco/index.html`.
