# Runtime-only image: CI builds target/app.jar with `mvn package` first.
FROM eclipse-temurin:17-jre

# VM Patcher finds the GitHub repo from this label. The release workflow passes
# --build-arg SOURCE_URL=https://github.com/<owner>/<repo>
ARG SOURCE_URL
LABEL org.opencontainers.image.source=$SOURCE_URL

# Non-root user that owns /data; the H2 database lives only there (mounted as a named volume).
RUN useradd --system --uid 10001 --no-create-home --shell /usr/sbin/nologin portal \
    && mkdir /data && chown portal /data

WORKDIR /app
COPY target/app.jar app.jar
USER portal

EXPOSE 8090
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
