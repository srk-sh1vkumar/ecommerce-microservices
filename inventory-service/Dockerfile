FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

# Create non-root user
RUN addgroup -g 1001 appgroup && \
    adduser -u 1001 -G appgroup -s /bin/sh -D appuser

# Install curl for health checks
RUN apk add --no-cache curl

# Copy pre-built application JAR (build it with Maven first)
COPY target/inventory-service-1.0.0.jar app.jar

# Download OpenTelemetry Java agent
RUN curl -L -o /app/opentelemetry-javaagent.jar \
    https://github.com/open-telemetry/opentelemetry-java-instrumentation/releases/latest/download/opentelemetry-javaagent.jar

# Create logs directory
RUN mkdir -p /app/logs && \
    chown -R appuser:appgroup /app

USER appuser

# Health check
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=5 \
  CMD curl -f http://localhost:8088/api/inventory/health || exit 1

# Base JVM configuration
ENV JAVA_OPTS_BASE="-server -Xmx512m -Xms256m -XX:+UseG1GC -XX:MaxGCPauseMillis=200"

# OpenTelemetry configuration
ENV OTEL_METRICS_EXPORTER="otlp"
ENV OTEL_LOGS_EXPORTER="otlp"
ENV OTEL_EXPORTER_OTLP_TIMEOUT="5000"

EXPOSE 8088

# Start with OpenTelemetry agent
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS_BASE -javaagent:/app/opentelemetry-javaagent.jar -jar app.jar"]
