# Stage 1: build the jar
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml maven-settings.xml ./
RUN for i in 1 2 3 4 5; do mvn -q -B -U -s maven-settings.xml dependency:go-offline && exit 0; echo "Download failed (attempt $i), retrying in 45s"; sleep 45; done; exit 1
COPY src ./src
RUN for i in 1 2 3 4 5; do mvn -q -B -U -s maven-settings.xml package -DskipTests && exit 0; echo "Build failed (attempt $i), retrying in 45s"; sleep 45; done; exit 1
# Stage 2: small runtime image
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
# Keep Java within the 512 MB free instance
ENV JAVA_TOOL_OPTIONS="-Xmx300m -XX:+UseSerialGC"
EXPOSE 8080
CMD ["java", "-jar", "app.jar"]