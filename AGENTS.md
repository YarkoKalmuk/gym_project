# Gym Project

This Maven application manages gym accounts, trainee and trainer profiles,
trainer assignments, and training sessions. Start the application with
`com.epam.gym.GymApplication`; use `GymFacade` as the application API for
business operations.

## Technology

- Java 21 and Maven 3.9+
- Spring Boot 3.5.16 and Spring Framework 6.2.19 with Java configuration and
  declarative transactions
- Jakarta Persistence with Hibernate ORM 6.6 and H2
- Spring Boot Actuator with Micrometer Prometheus metrics
- Spring Security (stateless, JWT bearer tokens through the OAuth2 resource server
  support) with PBKDF2 password hashing, and Java Util Logging
- Lombok for simple accessors, JUnit 5 and Mockito for tests, and JaCoCo for coverage

## Conventions

- Keep JPA entities in `com.epam.gym.entity` and database queries in
  `com.epam.gym.repository`. Use one entity and repository per domain table.
  Map the trainee–trainer join table as a many-to-many relationship.
- Use constructor injection for Spring collaborators. Keep business rules and
  multi-step transaction boundaries in services. Let the facade delegate and log
  successful writes after commit.
- Keep shared application settings in `application.properties` and environment
  settings in `application-local.properties`, `application-dev.properties`,
  `application-stg.properties`, and `application-prod.properties`. The default
  profile is `local`.
- Keep REST-specific configuration in `RestWebConfig`. Keep custom health
  indicators in `com.epam.gym.health` and custom Micrometer counters in
  `com.epam.gym.metrics`.
- Keep security rules in `SecurityConfig` and token, lockout, and logout code in
  `com.epam.gym.security`. All REST operations need a JWT bearer token except
  trainee and trainer registration and login; controllers use the authenticated
  user and role (`RestCredentials`) and never re-read passwords. Keep the JWT
  secret in `GYM_JWT_SECRET`, and CORS settings under `gym.cors.*`. Do not
  include credentials or personal data in logs or metrics.
- Bind all user-provided query values as parameters. Store only password hashes
  and keep credentials and personal data out of logs.
- Keep the legacy CSV loader under `src/test`. Mock repositories in service
  unit tests and cover H2 mappings and transaction behavior with `*IT` tests.
- Run `mvn clean verify` with JDK 21. The build requires at least 80% production
  line coverage from unit tests.
- Commits must be authored by the repository owner only. AI agents must not
  add `Co-authored-by` trailers or otherwise appear as contributors.
