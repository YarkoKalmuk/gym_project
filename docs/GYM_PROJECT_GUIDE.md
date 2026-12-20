# Gym Project Guide

## What this project does

This Java 21 application manages gym trainees, trainers, trainer assignments, training sessions, and accounts. Its central API is `GymFacade`. The same application logic can be used directly through Spring (`GymApplication`) or through a REST API (`RestApplication`). Hibernate/JPA persists the domain in H2. The REST API accepts JSON and HTTP Basic credentials.

The main design is a three-layer application: web/controller code handles HTTP, the facade and services coordinate application rules and transactions, and repositories handle persistence. Entities represent stored domain data; DTOs and view records shape data crossing boundaries.

## Architecture and request flow

```text
HTTP request
  -> RequestTransactionFilter (request ID and request log)
  -> Controller (HTTP parsing, validation, and authentication)
  -> GymFacade (authentication for direct callers and successful-write logging)
  -> Service (business rules, authorization checks, transaction boundaries)
  -> Repository (parameterized JPA/Hibernate queries and persistence)
  -> H2 database
```

Spring binds HTTP requests to DTOs, which controllers pass to `GymFacade`. The facade maps DTOs to domain objects and maps service results back to response DTOs. Services validate rules, manage transactions, and call repositories without depending on API DTOs. `RestExceptionHandler` turns known exceptions into a consistent JSON error response.

Spring collaborators use constructor injection. `AppConfig` enables component scanning and transaction management. Read operations are generally marked read-only; mutating service methods use `@Transactional`. The facade logs successful writes after the service call returns, so the transaction has committed before the success log is emitted.

## Authentication and authorization

### Authentication

The REST API uses HTTP Basic authentication. A client sends `Authorization: Basic <base64(username:password)>`. Protected controllers declare a `@CurrentCredentials` parameter. `CredentialsArgumentResolver`, registered in `RestWebConfig`, reads the required header before the controller runs and uses `RestCredentials.fromAuthorization` to check the prefix, decode the value, and split it at the first colon. A missing header raises `MissingRequestHeaderException` and returns a 401 response. The resolver parses credentials; controller checks still authenticate them. This is stateless: credentials are presented and checked on each protected request; there is no server-side login session or bearer token.

`AccountService` retrieves a password hash from `UserAccountRepository` and calls Spring Security Crypto's `PasswordEncoder.matches` to compare the supplied password with that hash. `AppConfig` configures `Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8()`. On registration, `JpaTraineeRepository` and `JpaTrainerRepository` encode the generated password before persisting it. The plain password is returned once in the registration response; account storage keeps the hash. Password changes also encode the new password before replacing the old hash.

Protected controllers use `RestCredentials` to parse and authenticate credentials through the facade before invoking an operation. The facade authenticates again to protect direct Java callers, so HTTP requests typically verify credentials twice. Password changes also verify the current password inside the transaction and conditionally replace its hash to protect against concurrent changes.

`GET /api/authentication` checks credentials for either account type through `GymFacade.matchesAny`. A successful response is `200 OK`; invalid credentials produce an authentication failure. The endpoint does not create a session.

### Authorization

Trainer profile and update methods require `Role.TRAINER`; trainee methods require `Role.TRAINEE`. Training history requires the role belonging to the requested history. The controller and facade check the role and credentials, and training creation also requires the caller's username to match either participant. `TrainingService` retains the participant rule.

For profile routes that include `{username}`, controller methods use `RestCredentials.requirePathOwner` to ensure the URL username is the same as the credential username. This prevents a caller from changing the path to target another account.

The fixed training-type list allows any authenticated account. Registration is intentionally unauthenticated. Account active state is separate from identity checking: the authentication implementation checks credentials and role; active-state changes are explicit operations. There is no Spring Security filter-chain configuration in this project; authentication is initiated by controllers and the facade, using `AccountService` for credential verification.

### TrainingController specifically

`TrainingController` is rooted at `/api` and provides two operations:

- `POST /api/trainings`: validates a `TrainingCreateRequest`, authenticates the named participant, and delegates to `GymFacade.addTraining`. It passes trainee and trainer usernames, name, date, and duration; the type is `null` because this request model omits a type. `TrainingService` checks the participant rule, loads both profiles, defaults the training type to the trainer's specialization, and asks the repository to save the training. The successful response has no body.
- `GET /api/training-types`: parses and validates credentials with `gym.matchesAny` and returns the `TrainingTypeResponse` catalog supplied by the facade.

The controller is an HTTP adapter; the participant ownership rule and training creation workflow live in `TrainingService`, not in the controller.

## Logging and request tracking

Logging uses Java Util Logging. `RequestTransactionFilter` creates a transaction ID for each request, places it in `RequestTransactionContext` (a `ThreadLocal`), returns it in `X-Transaction-Id`, and writes a request summary. `RestApplication` registers this filter with embedded Tomcat. `AccountService` includes the request ID in authentication rejection warnings. `GymFacade` logs successful writes after committed service calls. Training-history query and registration-retry diagnostics use `FINE`; startup failures use `SEVERE`.

Credentials and personal details are not intended for logs. `Credentials.toString()` is customized to avoid exposing the password. `DatabaseLogging` restricts Hibernate JDBC error diagnostics so vendor code and SQL state remain useful without dumping potentially sensitive SQL values. `RestExceptionHandler` returns safe error summaries with timestamp, status, error, message, path, and transaction ID.

## Main source files

### Application setup

| File | Purpose |
|---|---|
| `src/main/java/com/epam/gym/GymApplication.java` | Non-REST entry point; starts the Spring context, performs startup checks, and closes it. |
| `src/main/java/com/epam/gym/RestApplication.java` | Starts Spring and embedded Tomcat, registers the transaction filter, and manages shutdown. |
| `src/main/java/com/epam/gym/config/AppConfig.java` | Configures property loading, H2 datasource, SQL initialization, JPA/Hibernate, transaction manager, PBKDF2 encoder, and component scanning. |
| `src/main/java/com/epam/gym/config/DatabaseLogging.java` | Filters Hibernate JDBC exception diagnostics to reduce exposure of query values. |
| `src/main/java/com/epam/gym/config/RestWebConfig.java` | Enables Spring MVC, scans web components, and configures validation and JSON converters. |
| `src/main/java/com/epam/gym/context/RequestTransactionContext.java` | Stores the current request transaction ID in a thread-local for log correlation. |

### Facade and services

| File | Purpose |
|---|---|
| `src/main/java/com/epam/gym/facade/GymFacade.java` | Public application interface. Delegates to services and emits success logs after writes complete. |
| `src/main/java/com/epam/gym/service/AccountService.java` | Credential verification, role-aware authentication, password changes, and active-state changes. |
| `src/main/java/com/epam/gym/service/CredentialGenerator.java` | Generates usernames/passwords, checks name-role availability, and retries registration after username uniqueness conflicts. |
| `src/main/java/com/epam/gym/service/TraineeService.java` | Trainee registration, profile operations, deletion, and trainer assignment management. |
| `src/main/java/com/epam/gym/service/TrainerService.java` | Trainer registration, updates, and profile lookup. |
| `src/main/java/com/epam/gym/service/TrainingService.java` | Creates sessions, enforces participant ownership, and queries role-scoped training history with date/name/type filters. |
| `src/main/java/com/epam/gym/service/TrainingTypeService.java` | Reads the fixed training-type catalog. |

### Domain and transfer models

| File | Purpose |
|---|---|
| `src/main/java/com/epam/gym/entity/User.java` | Shared account entity and parent of trainee and trainer, mapped with joined inheritance. |
| `src/main/java/com/epam/gym/entity/Trainee.java` | Trainee entity, date of birth/address, trainer many-to-many association, and training relationship. |
| `src/main/java/com/epam/gym/entity/Trainer.java` | Trainer entity, specialization and trainee many-to-many association. |
| `src/main/java/com/epam/gym/entity/Training.java` | Training-session entity linking trainee, trainer, type, name, date, and duration. |
| `src/main/java/com/epam/gym/entity/TrainingType.java` | Immutable catalog entity for session types and trainer specializations. |
| `src/main/java/com/epam/gym/model/Credentials.java` | Username/password value passed through the application; its string representation masks credentials. |
| `src/main/java/com/epam/gym/model/ProfileView.java` | Internal service projection containing a profile entity and its assignments. |
| `src/main/java/com/epam/gym/model/dto/` | Shared request and response DTOs used by controllers and the facade. |
| `src/main/java/com/epam/gym/model/TrainingInfo.java` | Entity-free result identifying a newly created training. |
| `src/main/java/com/epam/gym/model/TrainingView.java` | Compact training-history result model used by repository/service queries. |

### Repository layer

| File | Purpose |
|---|---|
| `src/main/java/com/epam/gym/repository/TraineeRepository.java` | Persistence contract for trainee lookup, update, deletion, assignments, and relationships. |
| `src/main/java/com/epam/gym/repository/TrainerRepository.java` | Persistence contract for trainer lookup, updates, trainee assignments, and unassigned-trainer queries. |
| `src/main/java/com/epam/gym/repository/TrainingRepository.java` | Persistence contract for training storage and history queries. |
| `src/main/java/com/epam/gym/repository/impl/JpaTraineeRepository.java` | JPA implementation for trainee records and trainer assignments; hashes passwords on create. |
| `src/main/java/com/epam/gym/repository/impl/JpaTrainerRepository.java` | JPA implementation for trainer records and relationships; hashes passwords on create. |
| `src/main/java/com/epam/gym/repository/impl/JpaTrainingRepository.java` | JPA implementation for training persistence and filtered training history. |
| `src/main/java/com/epam/gym/repository/TrainingTypeRepository.java` | Contract for listing and resolving training types. |
| `src/main/java/com/epam/gym/repository/UserAccountRepository.java` | Contract for account lookups and updates. |
| `src/main/java/com/epam/gym/repository/UsernameLookup.java` | Small abstraction used by credential generation to query username existence. |
| `src/main/java/com/epam/gym/model/Role.java` | Enum for the two account roles: trainee and trainer. |

### REST web layer

| File | Purpose |
|---|---|
| `src/main/java/com/epam/gym/web/RequestTransactionFilter.java` | Request filter for transaction IDs, response header propagation, and request logging. |
| `src/main/java/com/epam/gym/web/RestExceptionHandler.java` | Maps validation, authentication, not-found, conflict, and unexpected errors to REST responses. |
| `src/main/java/com/epam/gym/web/controller/AuthController.java` | Login check and password-change endpoints. |
| `src/main/java/com/epam/gym/web/controller/RestCredentials.java` | Parses HTTP Basic credentials and checks URL ownership. |
| `src/main/java/com/epam/gym/facade/ProfileMapper.java` | Converts between API DTOs and domain profiles for the facade. |
| `src/main/java/com/epam/gym/web/controller/TraineeController.java` | HTTP endpoints for trainee registration, profile, trainers, history, deletion, and active state. |
| `src/main/java/com/epam/gym/web/controller/TrainerController.java` | HTTP endpoints for trainer registration, profile, history, and active state. |
| `src/main/java/com/epam/gym/web/controller/TrainingController.java` | HTTP endpoints to add a training and list training types. |

### REST DTO files

DTOs live in `src/main/java/com/epam/gym/model/dto/`. They keep HTTP payloads separate from JPA entities.

| File | Purpose |
|---|---|
| `ActiveStateRequest.java` | Request body for setting an account's active flag. |
| `ChangePasswordRequest.java` | Validated new-password payload. |
| `model/Credentials.java` | Registration response and authenticated-call input; redacts its string representation. |
| `ErrorResponse.java` | Standard error payload including request transaction ID. |
| `TraineeProfileResponse.java` | Trainee profile and assigned-trainer response shape. |
| `TraineeRegistrationRequest.java` | Validated input fields for trainee registration. |
| `TraineeSummaryResponse.java` | Compact trainee representation for lists/relationships. |
| `TraineeUpdateRequest.java` | Validated trainee profile update payload. |
| `TrainerListUpdateRequest.java` | Replacement list of trainer usernames for a trainee. |
| `TrainerProfileResponse.java` | Trainer profile and assigned-trainee response shape. |
| `TrainerRegistrationRequest.java` | Validated input fields for trainer registration. |
| `TrainerSummaryResponse.java` | Compact trainer representation for lists/relationships. |
| `TrainerUpdateRequest.java` | Validated trainer profile update payload. |
| `TrainingCreateRequest.java` | Validated input for creating a session; participant names, session name/date, and duration. |
| `TrainingResponse.java` | Training history response shape. |
| `TrainingTypeResponse.java` | Training-type catalog response shape. |

## Database and configuration files

| File | Purpose |
|---|---|
| `src/main/resources/application.properties` | Default persistent H2 database URL and REST port. |
| `src/main/resources/db/V1__gym_schema.sql` | Creates account, profile, assignment, training, and type tables; seeds the training-type catalog. |
| `src/main/resources/db/migrate_to_joined_inheritance.sql` | Migrates the original H2 schema to joined inheritance; see the README for backup and migration instructions. |
| `src/test/resources/application.properties` | Test-only in-memory H2 configuration and empty CSV fixture location. |
| `pom.xml` | Maven dependencies, Java/Maven configuration, test and integration-test plugins, coverage reports, and coverage gate. |
| `AGENTS.md` | Repository-specific coding conventions and architecture requirements. |
| `README.md` | Setup instructions, API routes/examples, database settings, and logging/test overview. |

## Test and legacy files

Tests live under `src/test/java/com/epam/gym/`. Unit tests generally isolate services/controllers/repositories with Mockito; `*IT` classes exercise the Spring/JPA/H2 integration path.

| File or group | Purpose |
|---|---|
| `GymApplicationIT.java` | Tests application startup and persistence/restart behavior. |
| `GymRestWebIT.java` | End-to-end REST API integration checks. |
| `config/DatabaseLoggingTest.java` | Tests JDBC diagnostic filtering. |
| `config/JoinedInheritanceMigrationIT.java` | Tests migration from the original H2 schema. |
| `config/RestWebConfigTest.java` | Tests MVC web configuration. |
| `dao/DaoContextIT.java` | Tests persistence constraints and transactions against H2. |
| `facade/GymFacadeIT.java` | Integration tests for facade operations against configured persistence. |
| `facade/GymFacadeTest.java` | Unit tests for facade delegation and logging behavior. |
| `model/EntityEqualityTest.java` | Tests entity equality/hash behavior. |
| `repository/JpaProfileRepositoriesTest.java` | Tests JPA trainee/trainer mappings and repository behavior. |
| `repository/JpaTrainingRepositoryTest.java` | Tests training repository persistence and queries. |
| `repository/PersistenceTestSupport.java` | Shared setup/helpers for persistence tests. |
| `repository/UserAccountRepositoryTest.java` | Tests account lookup, password hash, role, and state queries. |
| `service/AuthenticatedServicesTest.java` | Tests account credential verification and service business operations. |
| `service/CredentialGeneratorTest.java` | Tests credential generation and name/role rules. |
| `service/RegistrationRetryTest.java` | Tests retry behavior for username uniqueness conflicts. |
| `service/ServiceTest.java` | Unit tests for service business logic. |
| `storage/CsvReader.java` | Test-only legacy CSV reader. |
| `storage/CsvReaderTest.java` | Tests CSV parsing. |
| `storage/StorageInitializer.java` | Test-only fixture loader for legacy data. |
| `storage/StorageInitializerTest.java` | Unit tests for legacy initialization logic. |
| `web/RequestTransactionFilterTest.java` | Tests transaction ID setup, response header, and request logging behavior. |
| `web/RestExceptionHandlerTest.java` | Tests exception-to-HTTP error mapping. |
| `web/controller/GymRestControllersTest.java` | Tests REST controller request handling. |
| `facade/ApplicationModelsTest.java` | Tests facade mapping between API DTOs and domain objects. |
| `src/test/resources/data/gym.csv` | Sample legacy gym records for tests. |
| `src/test/resources/empty.csv` | Empty fixture used by tests. |
| `src/test/resources/mockito-extensions/org.mockito.plugins.MockMaker` | Configures Mockito's mock maker for the test environment. |

## Other repository documents

| File | Purpose |
|---|---|
| `GYM Project overview.pdf` | Supplied project brief or overview document. |
| `Task_Hibernate.pdf` | Hibernate task specification/reference. |
| `Task_Rest.pdf` | REST task specification/reference. |

## Running and checking the project

Use JDK 21 and Maven 3.9+. `mvn clean verify` runs the build, unit tests, integration tests, and JaCoCo coverage checks. The configured production line coverage minimum is 80% from unit tests. Run `com.epam.gym.GymApplication` for the Spring application context or `com.epam.gym.RestApplication` for the HTTP server on port 8080. The default database is file-backed at `./data/gym`; tests use isolated in-memory H2 databases.

## Useful distinctions

- The facade is the application's public entry point, while controllers are the REST transport entry points.
- Authentication and role/ownership authorization live in application/service logic; HTTP Basic is only how the REST caller supplies credentials.
- Passwords are generated and returned at registration, but persisted only as PBKDF2 hashes.
- Trainer assignments are a many-to-many relation through `trainee_trainer`; a training session is a separate historical record linking both people.
- The CSV loader is test-only legacy support; production persistence uses JPA repositories and H2.
