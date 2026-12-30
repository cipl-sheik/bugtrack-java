# bugtracking-opentelemetry-agentless-spring

This module allows the use of BugTrack with OpenTelemetry in SpringBoot without an agent by using the OpenTelemetry Spring Boot Starter.
For guidance on when to use this module instead of the agent, please have a look at the [OpenTelemetry Spring Boot Starter documentation](https://opentelemetry.io/docs/zero-code/java/spring-boot-starter/).

## How to use it

Add the latest `bugtracking-opentelemetry-agentless-spring` module as a dependency to your BugTrack enabled [SpringBoot](https://docs.bugtracking.io/platforms/java/guides/spring-boot/) application and add the following to your `application.properties`:

```properties
# OTEL configuration
otel.propagators=tracecontext,baggage,bugtracking
otel.logs.exporter=none
otel.metrics.exporter=none
otel.traces.exporter=none
```

This module will automatically configure OpenTelemetry and BugTrack for you.

With the dependency and configuration in place, just run your SpringBoot application as usual.
