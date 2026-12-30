# BugTrack Sample Android App

Sample application demonstrating how to use the BugTrack Android SDK, including core functionality (error reporting, tracing, session replay,
profiling) and integrations (Compose, OkHttp, SQLite, etc.).

## How to run it?

Install the app on your device or emulator:

```
./gradlew -p bugtracking-android-integration-tests :bugtracking-samples-android:installDebug
```

or open the `bugtracking-android-integration-tests` directory in Android Studio and run the `bugtracking-samples-android` configuration.

The sample is part of [`bugtracking-android-integration-tests`](../README.md), a separate Gradle build that includes the SDK build, so changes to the SDK show up in the next build of the sample, with nothing to publish first.
The SDK build doesn't include it, so `./gradlew` from the repository root doesn't build, lint or format the sample.

You can also apply the [BugTrack Android Gradle Plugin](https://github.com/getbugtracking/bugtracking-android-gradle-plugin) (SAGP) when building (not applied by default):

```
./gradlew -p bugtracking-android-integration-tests :bugtracking-samples-android:installDebug -PuseSagp
```

In Android Studio, add `useSagp=` (empty value) to `gradle.properties`, or pass `-PuseSagp` as a Gradle project property.

For LLM-driven verification, use `adb` to inspect and interact with the running emulator. Compose-based screens often expose stable
`Modifier.testTag()` values, which can be used with the UI hierarchy dump to locate controls reliably.

## Build modes

### With or without SAGP

The sample app can be built with or without the SAGP.

| Gradle Property | Required | Purpose                                                                                         |
|-----------------|----------|-------------------------------------------------------------------------------------------------|
| `useSagp`       | No       | When present, apply SAGP when building the sample app. Omit the property to build without SAGP. |

You can configure SAGP properties via the lambda passed to `extensions.configure<BugTrackPluginExtension>("bugtracking")` in the sample app's
`build.gradle.kts` file.

### Testing an unpublished SAGP build

`-PuseSagp` builds check `mavenLocal()` first when resolving SAGP. To test a local SAGP branch:

1. In your `bugtracking-android-gradle-plugin` checkout, temporarily set a unique local version in `plugin-build/gradle.properties` (e.g.
   `6.10.0-LOCAL`) and publish to Maven Local:

```
./gradlew -p plugin-build publishToMavenLocal
```

Re-run `publishToMavenLocal` after each SAGP change.

2. Temporarily bump the `sagp` pin in `gradle/libs.versions.toml` to match that version.

Then build from bugtracking-java:

```
./gradlew -p bugtracking-android-integration-tests :bugtracking-samples-android:installDebug -PuseSagp
```

## Viewing SDK output

### Locally

Debug builds enable SDK debug logging, so captured envelopes are printed to logcat (tag `BugTrack`):

```
adb logcat -s BugTrack
```

### On BugTrack UI

By default, SDK output produced by the sample app appears under the [bugtracking-sdk test project](https://bugtracking-sdks.bugtracking.io/issues/?project=5428559).
To redirect them to your own project, replace the test DSN (i.e., the `com.ciplnew.bugtracking.dsn` `meta-data` value in `src/main/AndroidManifest.xml`
with your own.
