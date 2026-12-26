FROM gradle:9.9.4-jdk21 AS builder
WORKDIR /usr/src/app
COPY build.gradle settings.gradle gradle.properties ./
COPY src/main ./src/main
RUN gradle --no-daemon quarkusBuild

FROM gcr.io/distroless/java21-debian13:nonroot@sha256:249e69f52732caa6fe4d316fbad209a624ca9652f9c3f61a0dfc91105bdee0e3
WORKDIR /app
COPY --from=builder /usr/src/app/build/quarkus-app/ ./
EXPOSE __APP_PORT__ __MANAGEMENT_PORT__
USER 65532:65532
CMD ["quarkus-run.jar"]
