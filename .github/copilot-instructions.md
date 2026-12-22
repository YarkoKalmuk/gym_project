# Gym Project Copilot instructions

Gym Project is a Java 21 and Maven application using Spring Framework,
Hibernate/Jakarta Persistence, and H2. It manages gym profiles, trainer
assignments, and training sessions through `GymFacade`. See
[AGENTS.md](../AGENTS.md) for the full stack and repository conventions.

- Use four-space indentation and constructor injection. Follow the existing
  package layout and naming.
- Place JPA entities in `entity` and queries in the corresponding
  `repository`. Use a JPA many-to-many mapping for trainer assignments.
- Put validation and multi-step transactions in services. Keep the facade
  focused on delegation and after-commit logging.
- Bind query parameters. Keep plaintext credentials out of storage and logs.
- Keep the legacy CSV fixtures in test sources. Mock repositories in service
  unit tests and use H2 for persistence integration tests. Run `mvn clean verify`
  with JDK 21 before opening a pull request.
