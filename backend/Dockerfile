# Build context: root of the repository (the samples are packaged with the application).
FROM maven:3.9.16-eclipse-temurin-25 AS build
WORKDIR /src/backend
COPY backend/pom.xml .
COPY samples ../samples
COPY backend/src ./src
RUN --mount=type=cache,target=/root/.m2 --mount=type=secret,id=extra_ca \
    if [ -s /run/secrets/extra_ca ]; then keytool -importcert -noprompt -cacerts -storepass changeit -alias extra -file /run/secrets/extra_ca; fi \
    && mvn -B -q package -DskipTests \
    && java -Djarmode=tools -jar target/datashield.jar extract --layers --launcher --destination /layers

FROM eclipse-temurin:25-jre-alpine
# Fixes published after the base image. The layer is cached: build with --no-cache to look for newer ones.
RUN --mount=type=secret,id=extra_ca if [ -s /run/secrets/extra_ca ]; then export SSL_CERT_FILE=/run/secrets/extra_ca; fi; apk upgrade --no-cache
RUN addgroup -S -g 10001 app && adduser -S -u 10001 -G app app && install -d -o app -g app -m 0700 /data
WORKDIR /app
COPY --from=build /layers/dependencies/ ./
COPY --from=build /layers/spring-boot-loader/ ./
COPY --from=build /layers/snapshot-dependencies/ ./
COPY --from=build /layers/application/ ./
USER 10001
ENV STORAGE_PATH=/data JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=65 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=4s --start-period=60s --retries=6 CMD wget -qO /dev/null http://127.0.0.1:8081/actuator/health/readiness || exit 1
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
