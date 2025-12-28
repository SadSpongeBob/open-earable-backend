# Stage 1: Build Maven dependencies and cache them
FROM maven:3.9.6-amazoncorretto-21-debian AS base

WORKDIR /usr/local/app

# Copy pom.xml and download dependencies
COPY ./pom.xml ./

# Go offline with Maven to cache dependencies
RUN mvn clean dependency:go-offline -B

# Stage 2: Build the application
FROM maven:3.9.6-amazoncorretto-21-debian AS builder

WORKDIR /usr/local/app

# Copy cached dependencies from the base stage
COPY --from=base /root/.m2 /root/.m2

# Copy the entire project
COPY ./ ./

# Build the project and package the JAR
RUN mvn --batch-mode -DskipTests package

# Stage 3: Use a lightweight distroless image for the final build
FROM gcr.io/distroless/java21-debian12

EXPOSE 8080
WORKDIR /usr/local/app

# Copy the JAR file from the builder stage
COPY --from=builder /usr/local/app/target/open-earable-backend-1.0-SNAPSHOT.jar ./server.jar

# Copy other required resources
COPY ./src/main/resources ./


# Run the application
CMD ["-Djava.security.egd=file:/dev/./urandom", "-jar", "/usr/local/app/server.jar"]