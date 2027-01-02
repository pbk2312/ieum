# syntax=docker/dockerfile:1

FROM eclipse-temurin:21-jdk-noble AS builder
WORKDIR /workspace
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle gradle
COPY src src
# 테스트는 Testcontainers 때문에 Docker 가 필요하므로 이미지 빌드에서 실행하지 않는다
RUN --mount=type=cache,id=planning-service-gradle,target=/root/.gradle \
    ./gradlew bootJar --no-daemon --console=plain
RUN java -Djarmode=tools -jar build/libs/application.jar extract --layers --destination extracted

FROM eclipse-temurin:21-jre-noble
WORKDIR /application
# 베이스 이미지가 다시 빌드되기 전에 Ubuntu 보안 업데이트가 먼저 나온다
RUN apt-get update && apt-get upgrade -y && rm -rf /var/lib/apt/lists/*
RUN useradd --system --no-create-home ieum
COPY --from=builder /workspace/extracted/dependencies/ ./
COPY --from=builder /workspace/extracted/spring-boot-loader/ ./
COPY --from=builder /workspace/extracted/snapshot-dependencies/ ./
COPY --from=builder /workspace/extracted/application/ ./
USER ieum
EXPOSE 8082
HEALTHCHECK --interval=10s --timeout=3s --start-period=60s --retries=5 \
    CMD curl -fsS http://localhost:8082/actuator/health || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "application.jar"]
