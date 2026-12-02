# Stage 1: Build JAR with Maven Wrapper
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw dependency:go-offline -B

COPY src/ src/
RUN ./mvnw package -DskipTests -B

# Stage 2: Minimal non-root runtime
FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app

# Pull in Alpine security fixes released after the base image was built.
RUN apk upgrade --no-cache && addgroup -S riftradar && adduser -S riftradar -G riftradar
COPY --from=build /app/target/*.jar app.jar
RUN chown -R riftradar:riftradar /app

USER riftradar:riftradar
# 8080 = public API, 9091 = private management/metrics port (do not publish)
EXPOSE 8080 9091

HEALTHCHECK --interval=30s --timeout=5s --start-period=25s --retries=3 \
  CMD wget -qO- "http://127.0.0.1:${PORT:-8080}/readyz" || exit 1

# JVM flags live in JAVA_TOOL_OPTIONS so small hosts (e.g. 512 MB free tiers) can override them.
ENV JAVA_TOOL_OPTIONS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0"
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
