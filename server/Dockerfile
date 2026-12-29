# Only packages files that Gradle has already built, so it needs no emulation for other architectures:
#   ./gradlew :server:installDist :app:web:wasmJsBrowserDistribution
#   docker build -f server/Dockerfile -t gear-server .
# The digest makes sure that the image is the same from every registry, see scripts/ci/registries.sh.
ARG REGISTRY=public.ecr.aws/docker/library
FROM ${REGISTRY}/eclipse-temurin:21-jre@sha256:29a28010cbba870b62ada5c495c258393aef8476c9ba886059de4901024bbd6b

COPY server/build/install/server/lib /opt/gear/lib
COPY app/web/build/dist/wasmJs/productionExecutable /opt/gear/web

ENV PORT=8080 \
    WEB_ROOT=/opt/gear/web

USER 10001:10001
EXPOSE 8080

# Half of the container memory for the heap, because Netty, metaspace and threads need their share too.
# Java runs as the main process, so that it receives the stop signal and can finish open requests.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=50", "-XX:MaxDirectMemorySize=128m", "-XX:+ExitOnOutOfMemoryError", "-cp", "/opt/gear/lib/*", "com.floribe2000.climbinggear.server.shell.ApplicationKt"]
