# Only packages files that Gradle has already built, so it needs no emulation for other architectures:
#   ./gradlew :server:installDist :app:web:wasmJsBrowserDistribution
#   docker build -f server/Dockerfile -t gear-server .
FROM public.ecr.aws/docker/library/eclipse-temurin:21-jre

COPY server/build/install/server/lib /opt/gear/lib
COPY app/web/build/dist/wasmJs/productionExecutable /opt/gear/web

ENV PORT=8080 \
    WEB_ROOT=/opt/gear/web

USER 10001:10001
EXPOSE 8080

# Java runs as the main process, so that it receives the stop signal and can finish open requests.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-XX:+ExitOnOutOfMemoryError", "-cp", "/opt/gear/lib/*", "com.floribe2000.climbinggear.server.shell.ApplicationKt"]
