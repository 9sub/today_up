FROM eclipse-temurin:21-jdk AS builder
WORKDIR /workspace

ARG MODULE=api

COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
COPY app-common ./app-common
COPY app-domain ./app-domain
COPY app-api ./app-api
COPY app-worker ./app-worker

# 내려받은 라이브러리를 빌드끼리 나눠 써서 다시 빌드할 때 새로 받지 않는다.
RUN --mount=type=cache,target=/root/.gradle,sharing=locked \
    chmod +x gradlew \
    && ./gradlew :${MODULE}:bootJar -x test --no-daemon \
    && cp /workspace/app-${MODULE}/build/libs/*.jar /workspace/app.jar

FROM eclipse-temurin:21-jre
WORKDIR /app

COPY --from=builder /workspace/app.jar /app/app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
