# bugtracking-opentelemetry-otlp

This module provides a lightweight integration for using OpenTelemetry alongside the BugTrack SDK. It reads trace and span IDs from the OpenTelemetry `Context` so that BugTrack events (errors, logs, metrics) are correlated with OpenTelemetry traces.

Unlike the other `bugtracking-opentelemetry-*` modules, this module does not rely on OpenTelemetry for scope storage or span creation. It is intended for setups where OpenTelemetry handles performance/tracing and BugTrack handles errors, logs, metrics, and other products.

Please consult the documentation on how to install and use this integration in the [BugTrack Docs for Java](https://docs.bugtracking.io/platforms/java/).
