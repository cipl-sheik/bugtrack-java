# Module map

Upstream: getbugtracking/bugtracking-java `8.69.1`.

Published Maven artifacts for this release:

| Artifact | Role | Internal modules bundled |
| --- | --- | --- |
| `io.github.cipl-sheik:bugtracking` | Core error capture | `bugtracking` |
| `io.github.cipl-sheik:bugtracking-spring-boot` | Spring Boot 3 / Jakarta | `bugtracking-spring-boot`, `bugtracking-spring-boot-jakarta`, `bugtracking-spring-jakarta`, `bugtracking-servlet-jakarta`, core |
| `io.github.cipl-sheik:bugtracking-android` | Android crash capture | `bugtracking-android`, `bugtracking-android-core`, `bugtracking-android-ndk`, core |

Each app adds only one artifact. Spring and Android depend on core.

Left in the repo, unpublished: Boot 2, Boot 4, logging, tracing, replay, profiling, metrics, OpenTelemetry, and other integrations.

Samples kept: `bugtracking-samples-console`, `bugtracking-samples-spring-boot-jakarta`, Android sample/integration tests.
