# Gym Project

This Maven application manages gym accounts, trainee and trainer profiles,
trainer assignments, and training sessions. Use `GymFacade` as the application
entry point.

## Technology

- Java 21 and Maven 3.9+
- Spring Framework 6.2 with Java configuration and declarative transactions
- Jakarta Persistence with Hibernate ORM 6.6 and H2
- Spring Security Crypto for PBKDF2 password hashing and Java Util Logging
- Lombok for simple accessors, JUnit 5 and Mockito for tests, and JaCoCo for coverage

## Conventions

- Keep JPA entities in `com.epam.gym.entity` and database queries in
  `com.epam.gym.repository`. Use one entity and repository per domain table.
  Map the trainee–trainer join table as a many-to-many relationship.
- Use constructor injection for Spring collaborators. Keep business rules and
  multi-step transaction boundaries in services. Let the facade delegate and log
  successful writes after commit.
- Bind all user-provided query values as parameters. Store only password hashes
  and keep credentials and personal data out of logs.
- Keep the legacy CSV loader under `src/test`. Mock repositories in service
  unit tests and cover H2 mappings and transaction behavior with `*IT` tests.
- Run `mvn clean verify` with JDK 21. The build requires at least 80% production
  line coverage from unit tests.
