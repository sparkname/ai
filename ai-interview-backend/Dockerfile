# AI Interview Backend Dockerfile
# 多阶段构建：在镜像内完成 Maven 打包，本地 docker compose 无需预先生成 JAR

FROM maven:3.9.9-eclipse-temurin-17 AS builder

# 国内构建可传入 Maven 镜像，例如 https://maven.aliyun.com/repository/public
ARG MAVEN_MIRROR_URL=

WORKDIR /build

COPY pom.xml .
RUN if [ -n "$MAVEN_MIRROR_URL" ]; then \
      mkdir -p /root/.m2 && \
      printf '%s\n' \
        '<settings>' \
        '  <mirrors>' \
        '    <mirror>' \
        '      <id>cn-mirror</id>' \
        '      <mirrorOf>*</mirrorOf>' \
        "      <url>${MAVEN_MIRROR_URL}</url>" \
        '    </mirror>' \
        '  </mirrors>' \
        '</settings>' > /root/.m2/settings.xml; \
    fi
RUN mvn -B -q -DskipTests dependency:go-offline

COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:17-jre-alpine

LABEL maintainer="AI Interview Team"
LABEL version="1.0.0"
LABEL description="AI Interview Backend Service"

RUN apk add --no-cache wget \
    && addgroup -S appgroup && adduser -S appuser -G appgroup

WORKDIR /app

COPY --from=builder /build/target/ai-interview-backend-1.0.0.jar app.jar

RUN mkdir -p /app/logs && chown -R appuser:appgroup /app

USER appuser

ENV JAVA_OPTS="-Xmx512m -Xms256m -XX:+UseG1GC -XX:MaxGCPauseMillis=200"
ENV SPRING_PROFILES_ACTIVE=prod

HEALTHCHECK --interval=30s --timeout=10s --start-period=90s --retries=5 \
    CMD wget --no-verbose --tries=1 --spider http://127.0.0.1:8080/actuator/health/liveness || exit 1

EXPOSE 8080

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
