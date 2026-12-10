# syntax=docker/dockerfile:1
# 1-bosqich: Maven bilan jar yig'ish (JDK kerak)
FROM eclipse-temurin:21-jdk AS build
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw
# Bog'liqliklar alohida qatlam va keshda: pom.xml o'zgarmasa qayta yuklanmaydi
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q dependency:go-offline
COPY src src
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q package -DskipTests \
    && cp target/backend-*.jar /build/app.jar

# 2-bosqich: faqat JRE, root bo'lmagan foydalanuvchi
FROM eclipse-temurin:21-jre
RUN groupadd --system app && useradd --system --gid app --home-dir /app --shell /usr/sbin/nologin app \
    && mkdir -p /app /data/uploads && chown -R app:app /app /data
WORKDIR /app
COPY --from=build --chown=app:app /build/app.jar app.jar
USER app
ENV UPLOAD_DIR=/data/uploads
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
