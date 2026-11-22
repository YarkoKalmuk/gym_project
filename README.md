# Gym Project

A Java 21 and Spring Core module for managing gym trainees, trainers, and training
sessions. `GymFacade` provides the entry point for creating, updating, and looking
up profiles, deleting trainees, and creating and looking up training sessions.
Services handle business logic and DAOs store records in memory.

## Run the application

Use JDK 21 and Maven 3.9 or later.

```bash
mvn clean verify
mvn compile exec:java
```

Alternatively, run `com.epam.gym.GymApplication.main` in IntelliJ.

The entry point starts Spring, loads the CSV into the storage beans, logs successful
initialization, and closes the context.

To use external configuration with Maven:

```bash
mvn -Dgym.config=file:/absolute/path/application.properties compile exec:java
```

## Startup seed data

`StorageInitializer` reads one UTF-8 CSV file when the Spring context starts and
populates the existing trainee, trainer, and training map beans before DAO injection.
The sample file is `src/main/resources/data/gym.csv`.

The path is configured in `src/main/resources/application.properties`:

```properties
storage.data.path=classpath:data/gym.csv
```

To select a properties file outside the application, set the JVM option
`-Dgym.config=file:/absolute/path/application.properties` in the run configuration.
That properties file must define `storage.data.path`. For an external CSV, use
`storage.data.path=file:/absolute/path/gym.csv`. Relative file paths resolve from
the working directory, not from the properties file's directory.

### CSV format

The first row must contain this header, in this order:

```csv
entity,id,firstName,lastName,username,password,active,dateOfBirth,address,specialization,traineeId,trainerId,name,type,date,durationMinutes
```

Every row has all 16 columns. Leave fields unrelated to that entity empty.

| entity | Fields used |
| --- | --- |
| `trainee` | id, firstName, lastName, username, password, active, dateOfBirth, address |
| `trainer` | id, firstName, lastName, username, password, active, specialization |
| `training` | id, traineeId, trainerId, name, type, date, durationMinutes |

IDs are positive integers and unique within each entity type. Dates use
`yyyy-MM-dd`; active is `true` or `false`; duration is an integer number of minutes.
Trainee date of birth may be empty. Row order does not matter: training references
are checked after the whole file has been read.

Fields containing commas, quotes, or newlines must be wrapped in double quotes.
Double a quote inside a quoted field: `"12 Oak Street, ""Kyiv"""`.
Blank lines are ignored. A header-only file gives empty storage; comments are not
part of this CSV format.

Missing files, malformed CSV, duplicate IDs, and missing training participants
stop startup with a file and record error (or training ID for participant errors).
These checks protect file loading; service business validation stays minimal.
Seed credentials are loaded as supplied; newly created profiles get generated
credentials. Checked-in passwords are fictional demo values.

The CSV supplies initial data only. Runtime changes remain in memory and are not
saved to disk. Restarting the context reloads the seed data.

## Entity equality

Trainees, trainers, and training sessions compare by concrete entity type and
assigned ID. An entity without an ID is equal only to itself. Their hash codes
stay stable when an ID is assigned. Training types compare by name, so keep the
name fixed while a training type is used as a hash-based collection key.

## Tests

Run `mvn clean verify` to build and test the project. The JaCoCo report is written
to `target/site/jacoco/index.html`. Tests use a header-only CSV by default and
cover Spring wiring, facade operations, credential generation, and CSV loading.
