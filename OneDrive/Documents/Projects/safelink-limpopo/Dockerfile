# ---- Stage 1: build the jar (needs the JDK and Maven) ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -q dependency:go-offline
COPY src src
# Tests are skipped here: they need a database, which the build machine does not have
RUN ./mvnw -q clean package -DskipTests

# ---- Stage 2: run it (only the small JRE, no Maven, no source code) ----
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
# Do not run as root
RUN addgroup -S app && adduser -S app -G app
USER app
COPY --from=build /app/target/*.jar app.jar
# The app listens on the PORT environment variable (default 8080)
EXPOSE 8080
# Memory flags for a 512 MB container: the JVM may use 70% of the container memory
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-XX:+UseSerialGC", "-jar", "app.jar"]
