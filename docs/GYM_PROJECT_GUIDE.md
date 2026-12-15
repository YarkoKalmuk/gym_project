# Gym Project Guide

## What this project does

This Java 21 application manages gym trainees, trainers, trainer assignments, training sessions, and accounts. Its central API is `GymFacade`. The same application logic can be used directly through Spring (`GymApplication`) or through a REST API (`RestApplication`). Hibernate/JPA persists the domain in H2. The REST API accepts JSON and HTTP Basic credentials.

The main design is a three-layer application: web/controller code handles HTTP, the facade and services coordinate application rules and transactions, and repositories handle persistence. Entities represent stored domain data; DTOs and view records shape data crossing boundaries.

## Architecture and request flow

```text
HTTP request
  -> RequestTransactionFilter (request ID and request log)
  -> Controller (HTTP parsing, validation, DTO mapping)
  -> GymFacade (application entry point and successful-write logging)
  -> Service (business rules, authorization checks, transaction boundaries)
  -> Repository (parameterized JPA/Hibernate queries and persistence)
  -> H2 database
```

A controller converts the HTTP request into a `Credentials` value and domain arguments. It delegates to `GymFacade`, which delegates to the appropriate service. Services validate rules and call repositories. Results return upward and are mapped into response DTOs. `RestExceptionHandler` turns known exceptions into a consistent JSON error response.

Spring collaborators use constructor injection. `AppConfig` enables component scanning and transaction management. Read operations are generally marked read-only; mutating service methods use `@Transactional`. The facade logs successful writes after the service call returns, so the transaction has committed before the success log is emitted.

## Authentication and authorization

### Authentication

The REST API uses HTTP Basic authentication. A client sends `Authorization: Basic <base64(username:password)>`. `RestCredentials.fromAuthorization` checks the prefix, decodes the value, and splits it at the first colon. It returns a `Credentials` record. This is stateless: credentials are presented and checked on each protected request; there is no server-side login session or bearer token.

`AccountService` retrieves a password hash from `UserAccountRepository` and calls Spring Security Crypto's `PasswordEncoder.matches` to compare the supplied password with that hash. `AppConfig` configures `Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8()`. On registration, `JpaTraineeRepository` and `JpaTrainerRepository` encode the generated password before persisting it. The plain password is returned once in the registration response; account storage keeps the hash. Password changes also encode the new password before replacing the old hash.

`GET /api/authentication` checks credentials for either account type through `GymFacade.matchesAny`. A successful response is `200 OK`; invalid credentials produce an authentication failure. The endpoint does not create a session.

### Authorization

Authorization is enforced in the service layer, per operation. `AccountService.requireAuthentication(credentials, role)` ensures the username exists in the requested role and the password matches. Trainer profile and update methods require `Role.TRAINER`; trainee methods require `Role.TRAINEE`. Training history requires the role belonging to the requested history. The training creation flow requires the caller's username to match either the trainee or trainer named in the request, then authenticates that caller under the corresponding role.

For profile routes that include `{username}`, controller methods use `RestCredentials.requirePathOwner` to ensure the URL username is the same as the credential username. This prevents a caller from changing the path to target another account. The service layer still performs authentication and role checks; the controller path check supplements those checks.

The fixed training-type list allows any authenticated account. Registration is intentionally unauthenticated. Account active state is separate from identity checking: the authentication implementation checks credentials and role; active-state changes are explicit operations. There is no Spring Security filter-chain configuration in this project; these checks are implemented by controllers and services.

### TrainingController specifically

`TrainingController` is rooted at `/api` and provides two operations:

- `POST /api/trainings`: validates a `TrainingCreateRequest`, parses Basic credentials, and delegates to `GymFacade.addTraining`. It passes trainee and trainer usernames, name, date, and duration; the type is `null` because this request model omits a type. `TrainingService` authenticates the caller as one of the named participants, loads both profiles, defaults the training type to the trainer's specialization, and asks the repository to save the training. The successful response has no body.
- `GET /api/training-types`: parses and validates credentials with `gym.matchesAny`, loads the catalog through the facade, and maps each item to `TrainingTypeResponse`.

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
| `src/main/java/com/epam/gym/service/TraineeService.java` | Trainee registration, profile operations, deletion, trainer assignment management, and authenticated trainee actions. |
| `src/main/java/com/epam/gym/service/TrainerService.java` | Trainer registration and updates, profile lookup, and trainer-role authentication. |
| `src/main/java/com/epam/gym/service/TrainingService.java` | Creates sessions, authenticates training participants, and queries role-scoped training history with date/name/type filters. |
| `src/main/java/com/epam/gym/service/TrainingTypeService.java` | Reads the fixed training-type catalog. |

### Domain and transfer models

| File | Purpose |
|---|---|
| `src/main/java/com/epam/gym/entity/User.java` | Shared mapped superclass for user identity/account fields and entity identity behavior. |
| `src/main/java/com/epam/gym/entity/UserAccount.java` | Shared persisted account row with profile names, username, password hash, and active flag. |
| `src/main/java/com/epam/gym/entity/Trainee.java` | Trainee entity, date of birth/address, trainer many-to-many association, and training relationship. |
| `src/main/java/com/epam/gym/entity/Trainer.java` | Trainer entity, specialization and trainee many-to-many association. |
| `src/main/java/com/epam/gym/entity/Training.java` | Training-session entity linking trainee, trainer, type, name, date, and duration. |
| `src/main/java/com/epam/gym/entity/TrainingType.java` | Immutable catalog entity for session types and trainer specializations. |
| `src/main/java/com/epam/gym/model/Credentials.java` | Username/password value passed through the application; its string representation masks credentials. |
| `src/main/java/com/epam/gym/model/ProfileView.java` | Profile plus its related people (assigned trainers or trainees) for facade/controller mapping. |
| `src/main/java/com/epam/gym/model/TrainingView.java` | Compact training-history result model used by repository/service queries. |

### Repository layer

| File | Purpose |
|---|---|
| `src/main/java/com/epam/gym/repository/TraineeRepository.java` | Persistence contract for trainee lookup, update, deletion, assignments, and relationships. |
| `src/main/java/com/epam/gym/repository/TrainerRepository.java` | Persistence contract for trainer lookup, updates, trainee assignments, and unassigned-trainer queries. |
| `src/main/java/com/epam/gym/repository/TrainingRepository.java` | Persistence contract for training storage and history queries. |
| `src/main/java/com/epam/gym/repository/JpaTraineeRepository.java` | JPA implementation for trainee records and trainer assignments; hashes passwords on create. |
| `src/main/java/com/epam/gym/repository/JpaTrainerRepository.java` | JPA implementation for trainer records and relationships; hashes passwords on create. |
| `src/main/java/com/epam/gym/repository/JpaTrainingRepository.java` | JPA implementation for training persistence and filtered training history. |
| `src/main/java/com/epam/gym/repository/TrainingTypeRepository.java` | Reads and resolves training types using JPA. |
| `src/main/java/com/epam/gym/repository/UserAccountRepository.java` | Queries usernames/password hashes by role and performs account password/active-state updates. |
| `src/main/java/com/epam/gym/repository/UsernameLookup.java` | Small abstraction used by credential generation to query username existence. |
| `src/main/java/com/epam/gym/repository/Role.java` | Enum for the two account roles: trainee and trainer. |

### REST web layer

| File | Purpose |
|---|---|
| `src/main/java/com/epam/gym/web/RequestTransactionFilter.java` | Request filter for transaction IDs, response header propagation, and request logging. |
| `src/main/java/com/epam/gym/web/RestExceptionHandler.java` | Maps validation, authentication, not-found, conflict, and unexpected errors to REST responses. |
| `src/main/java/com/epam/gym/web/controller/AuthController.java` | Login check and password-change endpoints. |
| `src/main/java/com/epam/gym/web/controller/RestCredentials.java` | Parses HTTP Basic credentials and checks URL ownership. |
| `src/main/java/com/epam/gym/web/controller/RestMapper.java` | Converts between REST DTOs, domain objects, and response representations. |
| `src/main/java/com/epam/gym/web/controller/TraineeController.java` | HTTP endpoints for trainee registration, profile, trainers, history, deletion, and active state. |
| `src/main/java/com/epam/gym/web/controller/TrainerController.java` | HTTP endpoints for trainer registration, profile, history, and active state. |
| `src/main/java/com/epam/gym/web/controller/TrainingController.java` | HTTP endpoints to add a training and list training types. |

### REST DTO files

All DTOs live in `src/main/java/com/epam/gym/web/dto/` and define the JSON boundary. They keep HTTP payloads separate from JPA entities.

| File | Purpose |
|---|---|
| `ActiveStateRequest.java` | Request body for setting an account's active flag. |
| `ChangePasswordRequest.java` | Validated new-password payload. |
| `CredentialsResponse.java` | Registration response carrying the generated username and one-time plaintext password. |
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
| `src/test/resources/application.properties` | Test-only in-memory H2 configuration and empty CSV fixture location. |
| `pom.xml` | Maven dependencies, Java/Maven configuration, test and integration-test plugins, coverage reports, and coverage gate. |
| `AGENTS.md` | Repository-specific coding conventions and architecture requirements. |
| `README.md` | Setup instructions, API routes/examples, database settings, and logging/test overview. |

## Test and legacy files

Tests live under `src/test/java/com/epam/gym/`. Unit tests generally isolate services/controllers/repositories with Mockito or in-memory support; `*IT` classes exercise the Spring/JPA/H2 integration path.

| File or group | Purpose |
|---|---|
| `GymApplicationIT.java` | Tests application startup and persistence/restart behavior. |
| `GymRestWebIT.java` | End-to-end REST API integration checks. |
| `config/DatabaseLoggingTest.java` | Tests JDBC diagnostic filtering. |
| `config/InMemoryTestConfig.java` | Test Spring configuration for in-memory repositories and fixtures. |
| `config/RestWebConfigTest.java` | Tests MVC web configuration. |
| `dao/DaoContextIT.java` | Exercises the legacy DAO Spring context. |
| `dao/impl/IdGenerator.java` | Test-only ID generation support for in-memory DAOs. |
| `dao/impl/InMemoryTraineeDao.java` | Legacy in-memory trainee DAO retained for tests. |
| `dao/impl/InMemoryTrainerDao.java` | Legacy in-memory trainer DAO retained for tests. |
| `dao/impl/InMemoryTrainingDao.java` | Legacy in-memory training DAO retained for tests. |
| `dao/impl/InMemoryTrainerDaoTest.java` | Unit tests for the legacy in-memory trainer DAO. |
| `dao/impl/InMemoryTrainingDaoTest.java` | Unit tests for the legacy in-memory training DAO. |
| `facade/GymFacadeIT.java` | Integration tests for facade operations against configured persistence. |
| `facade/GymFacadeTest.java` | Unit tests for facade delegation and logging behavior. |
| `model/EntityEqualityTest.java` | Tests entity equality/hash behavior. |
| `repository/JpaProfileRepositoriesTest.java` | Tests JPA trainee/trainer mappings and repository behavior. |
| `repository/JpaTrainingRepositoryTest.java` | Tests training repository persistence and queries. |
| `repository/PersistenceTestSupport.java` | Shared setup/helpers for persistence tests. |
| `repository/UserAccountRepositoryTest.java` | Tests account lookup, password hash, role, and state queries. |
| `service/AuthenticatedServicesTest.java` | Tests role and credential checks in authenticated service operations. |
| `service/CredentialGeneratorTest.java` | Tests credential generation and name/role rules. |
| `service/RegistrationRetryTest.java` | Tests retry behavior for username uniqueness conflicts. |
| `service/ServiceTest.java` | Unit tests for service business logic. |
| `storage/CsvReader.java` | Test-only legacy CSV reader. |
| `storage/CsvReaderTest.java` | Tests CSV parsing. |
| `storage/StorageInitializer.java` | Test-only fixture loader for legacy data. |
| `storage/StorageInitializerIT.java` | Integration test for legacy fixture initialization. |
| `storage/StorageInitializerTest.java` | Unit tests for legacy initialization logic. |
| `web/RequestTransactionFilterTest.java` | Tests transaction ID setup, response header, and request logging behavior. |
| `web/RestExceptionHandlerTest.java` | Tests exception-to-HTTP error mapping. |
| `web/controller/GymRestControllersTest.java` | Tests REST controller request handling. |
| `web/controller/RestMapperTest.java` | Tests DTO and domain mapping. |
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
- The CSV loader and in-memory DAOs are test-only legacy support; production persistence uses JPA repositories and H2.
