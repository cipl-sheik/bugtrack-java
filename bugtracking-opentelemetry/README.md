# bugtracking-opentelemetry

## OpenTelemetry

More information on OpenTelemetry can be found on their [website](https://opentelemetry.io/) as well
as their docs and GitHub repos:
- https://opentelemetry.io/docs/instrumentation/java/getting-started/
- https://github.com/open-telemetry/opentelemetry-java
- https://github.com/open-telemetry/opentelemetry-java-instrumentation

## Modules

### [`bugtracking-opentelemetry-agent`](bugtracking-opentelemetry-agent/README.md)

Produces the BugTrack OpenTelemetry Java Agent `JAR` that can be used to auto instrument an 
application. Please see the module [README](bugtracking-opentelemetry-agent/README.md) for more details on how to use it.

### `bugtracking-opentelemetry-agentcustomization`

This contains customizations to the OpenTelemetry Java Agent such as registering the
`BugTrackSpanProcessor` and `BugTrackPropagator` as well as providing default properties that
enable the `bugtracking` propagator.

### `bugtracking-opentelemetry-bootstrap`

Classes that are loaded into the bootstrap classloader
(represented as `null` when invoking X.class.classLoader)
These are shared between the agent and the application and include things like storage,
utils, factory, tokens etc.

If you want to use BugTrack with OpenTelemetry without the agent,
you also need this module as a dependency.

### `bugtracking-opentelemetry-core`

Contains `BugTrackSpanProcessor` and `BugTrackPropagator` which are used by our Java Agent but can also
be used when manually instrumenting using OpenTelemetry. If you want to use OpenTelemetry without
the agent but still want some configuration convenience, you should rather use the
`bugtracking-opentelemetry-agentless` module or the `bugtracking-opentelemetry-agentless-spring` module if you are using Spring Boot.

### `bugtracking-opentelemetry-agentless`
Combines all modules and dependencies needed to use BugTrack with OpenTelemetry without the agent.

### `bugtracking-opentelemetry-agentless-spring`
Combines all modules and dependencies needed to use BugTrack with OpenTelemetry in Spring Boot without an agent.

## Running without an Agent
If you want to use BugTrack with OpenTelemetry without an agent, you can do so by adding the `bugtracking-opentelemetry-agentless` (or `bugtracking-opentelemetry-agentless-spring`) module as dependency to your project. 

And run your application with the following JVM arguments:
```
-Dotel.java.global-autoconfigure.enabled=true
```
You may also want to set the following environment variables to if you do not use OpenTelemetry exporters:
`OTEL_LOGS_EXPORTER=none;OTEL_METRICS_EXPORTER=none;OTEL_TRACES_EXPORTER=none`

Alternatively you can initialize OpenTelemetry programmatically like this:

```java
// Initialize OpenTelemetry by using the AutoConfiguredOpenTelemetrySdk which automatically
// registers the `BugTrackSpanProcessor` and `BugTrackPropagator` and others.
// Also, you need to disable the OTEL exporters if you do not use them.
AutoConfiguredOpenTelemetrySdk.builder()
  .setResultAsGlobal()
  .addPropertiesSupplier(() -> {
final Map<String, String> properties = new HashMap<>();
    properties.put("otel.logs.exporter", "none");
    properties.put("otel.metrics.exporter", "none");
    properties.put("otel.traces.exporter", "none");
    return properties;
  })
  .build();
```

And then initialize BugTrack as usual:

```java
// Initialize BugTrack
BugTrack.init(
    options -> {
    options.setDsn("...");
      ...
  }
)
```
