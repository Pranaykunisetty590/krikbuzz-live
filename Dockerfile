
# Build React frontend
FROM node:22-alpine AS frontend-build

WORKDIR /app/web

COPY web/package*.json ./
RUN npm ci

COPY web/ ./
RUN npm run build


# Build Spring Boot backend
FROM maven:3.9.9-eclipse-temurin-21 AS backend-build

WORKDIR /app

# Use alternative Maven Central mirror
COPY maven-settings.xml /root/.m2/settings.xml

COPY pom.xml .
COPY src ./src

# Include frontend production files
COPY --from=frontend-build /app/web/dist ./src/main/resources/static

RUN mvn -B clean package -DskipTests


# Run application
FROM eclipse-temurin:21-jre

WORKDIR /app

COPY --from=backend-build /app/target/krikbuzz-api-0.0.1-SNAPSHOT.jar app.jar

EXPOSE 8080

ENV PORT=8080

CMD ["sh", "-c", "mkdir -p /app/data && java -Dserver.port=${PORT:-8080} -jar app.jar"]
