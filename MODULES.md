# Module map

Upstream: getbugtracking/bugtracking-java `8.69.1`.

Published Maven artifacts for this release:

| Artifact | Role | What a customer gets |
| --- | --- | --- |
| `io.github.cipl-sheik:bugtracking` | Core error capture | This artifact alone |
| `io.github.cipl-sheik:bugtracking-spring-boot` | Spring Boot 3 / Jakarta | This artifact alone. Internals are bundled: `bugtracking-spring-boot-jakarta`, `bugtracking-spring-jakarta`, `bugtracking-servlet-jakarta`, `bugtracking-reactor`, and core |
| `io.github.cipl-sheik:bugtracking-android` | Android crash capture | Add this one coordinate. Maven also downloads `bugtracking-android-core`, `bugtracking-android-ndk`, and `bugtracking` |

Each app adds only one public artifact.

Android internals stay published instead of bundled: a fat AAR cannot regenerate each library `R` class with the consuming app's resource IDs.

Left in the repo, unpublished: Boot 2, Boot 4, logging, tracing, replay, profiling, metrics, OpenTelemetry, and other integrations.

Samples kept: `bugtracking-samples-console`, `bugtracking-samples-spring-boot-jakarta`, Android sample/integration tests.
