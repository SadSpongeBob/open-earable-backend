# API Service

API is the gateway access for the Open Earable infrastructure.
It is a service that provides the main functionalities such as
project management and video uploads.
The user database is also hosted inside the API service.
It is a general backend structure with connection to AWS S3 service.

### TODOs

+ Integration test + unit tests with jacoco integration

## General Architecture

- The project is following an interpretation of `DDD (Domain Driven Develpoment)` .

## Prerequisite

- Maven 4.0+
- Kotlin 1.9+
- Java 17+
- OpenJDK 21
- Docker
- docker-compose

The IDE used is intelliJ.

### Libraries & Frameworks

- Spring Boot 3.5.7
- Spring Data Elasticsearch
- Spring REST Docs -> Open API
- Testcontainers
- Arrow
- Kotest
- Jupiter

## Build

In order to get the application running you can go with one of the available options:

Note: Make sure that you are under the project directory inside terminal

- ### With Maven:
  1- First you should run:
  ```commandline
  mvn clean install
  ```

  2- Second set up the docker containers:
  ```commandline
  docker-compose up -d 
  ```

  3- And to start the application:
  ```commandline
  mvn spring-boot:run 
  ```

  4- To check if the data is processed and ingested you can check the following URLs:
- [Kibana](http://localhost:5601/app/management/data/index_management/indices)
- [OpenApi](http://localhost:8080/swagger-ui/index.html?#)

- ### With Docker:
  Note: to use docker you need to have docker-compose installed. 

  Using the following commands:
  ```commandline
  docker build -t api-gateway .
  docker run -p 8080:8080 api-gateway
  ```
  
After the first initialization you should be able to start the application just by going 
into the [application source](src/main/kotlin/com/openearable/api/ApiApplication.kt)
and running the ```main``` method. 

**_Important_**: the docker images should be running in order to run the app.


## Testing

In order to run the unit tests only run:

```commandline
mvn clean test
```

The coverage report will be generated under [unit test report](target/site/jacoco-ut)

In order to run the integration tests only run:

```commandline
mvn clean verify -DskipUTs=true
```

The coverage report will be generated under [integration test report](target/site/jacoco-it)

In order to run them all:

```commandline
mvn clean verify 
```

The coverage reports will be generated under [test reports](target/site)

- ### Submodules setup for stress testing:
  1- First you should run:
    ```commandline
    git submodule init
    git submodule update
    ```
  2- Second you should run:
    ```commandline
    cd api-performance-testing
    mvn clean compile
    ```
  3- If you want to run a specific test you can run:
    ```commandline
    mvn gatling:test '-DclassName=tests.SmokeTest'
    ```


## Disclaimers

+ The README file is only to be considered a resource in setting up the repository.
+ This file should NOT be treated as up-to-date.
+ The file can have uncovered topics.

## Test-Containers Support

This project
uses [Testcontainers at development time](https://docs.spring.io/spring-boot/docs/3.2.0/reference/html/features.html#features.testing.testcontainers.at-development-time).

Testcontainers have been configured to use the following Docker images:

* [`docker.elastic.co/elasticsearch/elasticsearch:8.4.0`](https://www.docker.elastic.co/r/elasticsearch)

Please review the tags of the used images and set them to the same as you're running in production.

```bash
docker-compose up -d
```

### Reference Documentation

For further reference, please consider the following sections:

* [Official Apache Maven documentation](https://maven.apache.org/guides/index.html)
* [Testcontainers Elasticsearch Container Reference Guide](https://java.testcontainers.org/modules/elasticsearch/)
* [Testcontainers Kafka Modules Reference Guide](https://java.testcontainers.org/modules/kafka/)
* [Spring Web](https://docs.spring.io/spring-boot/docs/3.2.0/reference/htmlsingle/index.html#web)
* [Spring Data Elasticsearch (Access+Driver)](https://docs.spring.io/spring-boot/docs/3.2.0/reference/htmlsingle/index.html#data.nosql.elasticsearch)
* [Spring for Apache Kafka](https://docs.spring.io/spring-boot/docs/3.2.0/reference/htmlsingle/index.html#messaging.kafka)
* [Spring REST Docs](https://docs.spring.io/spring-restdocs/docs/current/reference/html5/)
* [Testcontainers](https://java.testcontainers.org/)
* [Sprint Boot 3.0](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-3.0-Release-Notes)