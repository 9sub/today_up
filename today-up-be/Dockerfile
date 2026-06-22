FROM eclipse-temurin:21-jdk AS builder
WORKDIR /workspace

ARG MODULE=api

COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
COPY app-common ./app-common
COPY app-domain ./app-domain
COPY app-api ./app-api
COPY app-worker ./app-worker

RUN chmod +x gradlew \
    && ./gradlew :${MODULE}:bootJar -x test --no-daemon \
    && cp /workspace/app-${MODULE}/build/libs/*.jar /workspace/app.jar

FROM eclipse-temurin:21-jre
WORKDIR /app

COPY --from=builder /workspace/app.jar /app/app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
