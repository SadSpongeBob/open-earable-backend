# API Service

API is the gateway access for the Open Earable infrastructure.
It is a service that provides the main functionalities such as
project management and video uploads.
The user database is also hosted inside the API service.
It is a general backend structure with connection to AWS S3 service.

## General Architecture

- The project is following an interpretation of `DDD (Domain Driven Develpoment)` .

---

## Prerequisites

- **Java 17 (JDK 17)**
- **Maven 3.9+**
- **Docker**
- **Docker Compose**

> ⚠️ The project is configured for Java 17

### Docker Usage

Docker is required for:

- Running app in container
- Running local services (Redis, Elasticsearch)
- Running integration tests (Testcontainers)

### Recommended IDE

The project is developed and tested using **IntelliJ IDEA**.
While any IDE with Kotlin + Maven support should work, the recommended setup is:

- IntelliJ IDEA (Community or Ultimate)
- Kotlin plugin (bundled)
- Maven integration enabled

## Libraries & Frameworks

### Runtime Stack

- Spring Boot 3.5.7
- Spring Data Elasticsearch
- Arrow

### Testing Stack

- Testcontainers
- Kotest
- JUnit Jupiter

---

## Build & Run

> **Note:** Make sure you are inside the project root directory before executing the commands.

### Environment Variables

This project requires environment variables to be configured.

1️⃣ Copy the example file:

```bash
cp .env.example .env
```

2️⃣ Update the values inside .env according to your local setup.

> ⚠️ The application will not start correctly if the required environment variables are missing.

---

### Option 1: Run with Maven (Recommended for Development)

1️⃣ Build the project:

```bash
mvn clean install
```

2️⃣ Start required services (Redis, Elasticsearch, etc.):

```bash
docker compose up -d
```

3️⃣ Run the application:
```bash
mvn spring-boot:run
```

---

### Option 2: Run with Docker

1️⃣ Build the Docker image:

```bash
docker build -t api-gateway .
```

2️⃣ Run the container:

```bash
docker run --env-file .env -p 8080:8080 api-gateway
```

---

### Running from IntelliJ IDEA

After the initial setup (_option 1_), you can start the application directly from the IDE:

- Open `src/main/kotlin/com/openearable/api/ApiApplication.kt`
- Run the `main` function

> ⚠️ The required Docker containers (Redis, Elasticsearch) must be running before starting the application.

---

## Testing

The project separates **unit tests** and **integration tests**.

---

### Run Unit Tests Only

```bash
mvn clean test
```

Alternatively:

```bash
mvn clean verify -DskipITs=true
```

Unit tests are executed using the Maven Surefire Plugin.

---

### Run Integration Tests Only

```bash
mvn clean verify -DskipUTs=true
```
 
Integration tests are executed via the Maven Failsafe Plugin.

> ⚠️ Integration tests require Docker to be running (for Testcontainers).

---

### Run All Tests (Unit + Integration)

```bash
mvn clean verify
```

---

### Code Coverage Report

Code coverage is generated using JaCoCo.

The reports can be found under:
`/target/site/jacoco/`

[Click to open the report.](target/site/jacoco/index.html)

---

## Disclaimers

+ The README file is only to be considered a resource in setting up the repository.
+ This file should **not** be treated as up-to-date.
+ The file can have uncovered topics.

## Reference Documentation

For further reference, please consider the following sections:

* [Official Apache Maven documentation](https://maven.apache.org/guides/index.html)
* [Testcontainers Elasticsearch Container Reference Guide](https://java.testcontainers.org/modules/elasticsearch/)
* [Spring Web](https://docs.spring.io/spring-boot/docs/3.2.0/reference/htmlsingle/index.html#web)
* [Spring Data Elasticsearch (Access+Driver)](https://docs.spring.io/spring-boot/docs/3.2.0/reference/htmlsingle/index.html#data.nosql.elasticsearch)
* [Spring REST Docs](https://docs.spring.io/spring-restdocs/docs/current/reference/html5/)
* [Testcontainers](https://java.testcontainers.org/)
* [Sprint Boot 3.0](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-3.0-Release-Notes)