# 1-bosqich: Maven bilan yig'ish (JDK bor image)
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
# Avval faqat pom.xml — kutubxonalar alohida qatlamda keshlanadi,
# kod o'zgarganda qayta yuklanmaydi.
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 mvn -q -B dependency:go-offline
COPY src ./src
# Testlar haqiqiy PostgreSQL talab qiladi — image yig'ishda o'tkazilmaydi (alohida: ./mvnw test).
RUN --mount=type=cache,target=/root/.m2 mvn -q -B -DskipTests package \
    && cp target/backend-*.jar /app.jar

# 2-bosqich: faqat JRE — image kichik, ichida kompilyator va manba kodi yo'q
FROM eclipse-temurin:21-jre
# Root bo'lmagan foydalanuvchi: konteyner buzilsa ham tizimga root huquqi berilmaydi
RUN useradd --system --uid 10001 --create-home app \
    && mkdir -p /data/uploads && chown -R app:app /data
WORKDIR /app
COPY --from=build /app.jar app.jar
USER app
ENV UPLOAD_DIR=/data/uploads
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=3s --start-period=40s --retries=5 \
    CMD curl -fsS http://localhost:8080/actuator/health || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
