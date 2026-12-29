# Stage 1: Build Spring Boot JAR
FROM maven:3.9.6-eclipse-temurin-17 AS build
WORKDIR /app
COPY backend/pom.xml .
RUN mvn dependency:go-offline -B
COPY backend/src ./src
RUN mvn clean package -DskipTests -B

# Stage 2: Runtime Environment with Optional Tesseract OCR
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app

RUN apt-get update && \
    apt-get install -y --no-install-recommends tesseract-ocr tesseract-ocr-eng && \
    rm -rf /var/lib/apt/lists/*

RUN groupadd -r applyguard && useradd -r -g applyguard applyguard && \
    mkdir -p /var/applyguard/uploads && \
    chown -R applyguard:applyguard /app /var/applyguard

COPY --from=build /app/target/applyguard-0.0.1-SNAPSHOT.jar app.jar
USER applyguard

ENV PORT=8080
ENV UPLOAD_DIR=/var/applyguard/uploads
ENV TESSDATA_PREFIX=/usr/share/tesseract-ocr/4.00/tessdata

EXPOSE 8080
ENTRYPOINT ["sh", "-c", "java -Dserver.port=${PORT} -jar app.jar"]
