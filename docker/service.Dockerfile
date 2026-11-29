# syntax=docker/dockerfile:1
# One Dockerfile for every Spring Boot module: docker build --build-arg MODULE=business-core -f docker/service.Dockerfile .
FROM maven:3.9-eclipse-temurin-21 AS build
ARG MODULE
WORKDIR /src
COPY . .
RUN --mount=type=cache,target=/root/.m2,sharing=locked \
    mvn -B -q -pl "${MODULE}" -am package -DskipTests \
    && cp "${MODULE}/target/${MODULE}.jar" /app.jar

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S app -G app
USER app
WORKDIR /app
COPY --from=build /app.jar /app/app.jar
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
