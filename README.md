# AppRadar Java SDK

Error reporting client for AppRadar. This first release captures errors only.

Each application adds **one** Maven artifact:

| App type | Artifact |
| --- | --- |
| Plain Java | `io.github.cipl-sheik:bugtracking` |
| Spring Boot 3 / Jakarta | `io.github.cipl-sheik:bugtracking-spring-boot` |
| Android | `io.github.cipl-sheik:bugtracking-android` |

Version for this release: `1.0.0`.

Reporting is fire-and-forget. If AppRadar is down, the host application keeps running and the original exception is unchanged.

This release does not send performance traces, sessions, replay, profiling, metrics, logs, attachments, or client reports.

## Configuration

Set these environment variables:

| Variable | Purpose |
| --- | --- |
| `BUGTRACK_URL` | Ingest URL, for example `http://127.0.0.1:8080/api/v1/ingest` |
| `BUGTRACK_KEY` | Project API key, `btk_<prefix>_<secret>` |
| `BUGTRACK_DSN` | Optional alternative: `https://btk_<prefix>_<secret>@host[:port]/<project>` |
| `BUGTRACK_ENVIRONMENT` | Optional environment name |
| `BUGTRACK_ENABLED` | Set to `false` to turn reporting off |

If URL and key are missing, and no DSN is set, reporting stays off. The SDK does not crash the host application.

Events are posted as uncompressed JSON to `POST /api/v1/ingest` with header `X-BugTrack-Key`. A successful ingest response is HTTP `202`.

## Plain Java

```xml
<dependency>
  <groupId>io.github.cipl-sheik</groupId>
  <artifactId>bugtracking</artifactId>
  <version>1.0.0</version>
</dependency>
```

```java
import com.ciplnew.bugtracking.BugTrack;

public final class Application {
  public static void main(String[] args) {
    BugTrack.init();
    BugTrack.captureException(new IllegalStateException("checkout failed"));
  }
}
```

Uncaught exceptions are captured automatically after `BugTrack.init()`.

## Spring Boot 3

Add only the Spring Boot artifact. It already includes the core client.

```xml
<dependency>
  <groupId>io.github.cipl-sheik</groupId>
  <artifactId>bugtracking-spring-boot</artifactId>
  <version>1.0.0</version>
</dependency>
```

The starter auto-configures from the `BUGTRACK_*` environment variables. Controller exceptions are reported. HTTP responses in the `400-599` range are also reported when no exception was thrown, and those events include `response.status`.

## Android

Add only the Android artifact:

```kotlin
dependencies {
  implementation("io.github.cipl-sheik:bugtracking-android:1.0.0")
}
```

Initialize with the same `BUGTRACK_*` values. Android crash, ANR, and native crash capture from the upstream Android SDK remain available. Session replay is not included in this release.

## License

MIT. See [LICENSE](LICENSE). Upstream copyright notices are retained.
