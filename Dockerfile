# Multi-stage build: Maven builds the jar, a slim JRE runs it (docs/06 §7).
FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN ./mvnw -q -B dependency:go-offline
COPY src src
RUN ./mvnw -q -B -DskipTests package && cp target/*.jar app.jar

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 shop && mkdir -p /data/uploads && chown shop /data/uploads
COPY --from=build /src/app.jar app.jar
USER shop
ENV SHOP_STORAGE_ROOT=/data/uploads TZ=UTC
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
