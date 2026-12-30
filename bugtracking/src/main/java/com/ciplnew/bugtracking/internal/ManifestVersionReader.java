package com.ciplnew.bugtracking.internal;

import com.ciplnew.bugtracking.IBugTrackLifecycleToken;
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage;
import com.ciplnew.bugtracking.util.AutoClosableReentrantLock;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLConnection;
import java.util.Enumeration;
import java.util.jar.Attributes;
import java.util.jar.Manifest;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@ApiStatus.Internal
public final class ManifestVersionReader {
  private static volatile @Nullable ManifestVersionReader INSTANCE;
  private static final @NotNull AutoClosableReentrantLock staticLock =
      new AutoClosableReentrantLock();
  private volatile boolean hasManifestBeenRead = false;
  private final @NotNull VersionInfoHolder versionInfo = new VersionInfoHolder();
  private @NotNull AutoClosableReentrantLock lock = new AutoClosableReentrantLock();

  public static @NotNull ManifestVersionReader getInstance() {
    if (INSTANCE == null) {
      try (final @NotNull IBugTrackLifecycleToken ignored = staticLock.acquire()) {
        if (INSTANCE == null) {
          INSTANCE = new ManifestVersionReader();
        }
      }
    }

    return INSTANCE;
  }

  private ManifestVersionReader() {}

  public @Nullable VersionInfoHolder readOpenTelemetryVersion() {
    readManifestFiles();
    if (versionInfo.sdkVersion == null) {
      return null;
    }
    return versionInfo;
  }

  public void readManifestFiles() {
    if (hasManifestBeenRead) {
      return;
    }

    try (final @NotNull IBugTrackLifecycleToken ignored = lock.acquire()) {
      if (hasManifestBeenRead) {
        return;
      }
      final @NotNull Enumeration<URL> resources =
          ClassLoader.getSystemClassLoader().getResources("META-INF/MANIFEST.MF");
      while (resources.hasMoreElements()) {
        try {
          final @NotNull URLConnection connection = resources.nextElement().openConnection();
          // Disable caches to avoid leaking jar-backed inflater state.
          connection.setUseCaches(false);

          try (final @NotNull InputStream inputStream = connection.getInputStream()) {
            final @NotNull Manifest manifest = new Manifest(inputStream);
            final @Nullable Attributes mainAttributes = manifest.getMainAttributes();
            if (mainAttributes != null) {
              final @Nullable String name =
                  mainAttributes.getValue("BugTrack-Opentelemetry-SDK-Name");
              final @Nullable String version = mainAttributes.getValue("Implementation-Version");
              final @Nullable String sdkName = mainAttributes.getValue("BugTrack-SDK-Name");
              final @Nullable String packageName =
                  mainAttributes.getValue("BugTrack-SDK-Package-Name");

              if (name != null && version != null) {
                versionInfo.sdkName = name;
                versionInfo.sdkVersion = version;
                final @Nullable String otelVersion =
                    mainAttributes.getValue("BugTrack-Opentelemetry-Version-Name");
                if (otelVersion != null) {
                  BugTrackIntegrationPackageStorage.getInstance()
                      .addPackage("maven:io.opentelemetry:opentelemetry-sdk", otelVersion);
                  BugTrackIntegrationPackageStorage.getInstance().addIntegration("OpenTelemetry");
                }
                final @Nullable String otelJavaagentVersion =
                    mainAttributes.getValue("BugTrack-Opentelemetry-Javaagent-Version-Name");
                if (otelJavaagentVersion != null) {
                  BugTrackIntegrationPackageStorage.getInstance()
                      .addPackage(
                          "maven:io.opentelemetry.javaagent:opentelemetry-javaagent",
                          otelJavaagentVersion);
                  BugTrackIntegrationPackageStorage.getInstance()
                      .addIntegration("OpenTelemetry-Agent");
                }
                if (name.equals("bugtrack.java.opentelemetry.agentless")) {
                  BugTrackIntegrationPackageStorage.getInstance()
                      .addIntegration("OpenTelemetry-Agentless");
                }
                if (name.equals("bugtrack.java.opentelemetry.agentless-spring")) {
                  BugTrackIntegrationPackageStorage.getInstance()
                      .addIntegration("OpenTelemetry-Agentless-Spring");
                }
              }

              if (sdkName != null
                  && version != null
                  && packageName != null
                  && sdkName.startsWith("bugtrack.java")) {
                BugTrackIntegrationPackageStorage.getInstance().addPackage(packageName, version);
              }
            }
          }
        } catch (Exception e) {
          // ignore
        }
      }
    } catch (IOException e) {
      // ignore
    } finally {
      hasManifestBeenRead = true;
    }
  }

  public static final class VersionInfoHolder {
    private volatile @Nullable String sdkName;
    private volatile @Nullable String sdkVersion;

    public @Nullable String getSdkName() {
      return sdkName;
    }

    public @Nullable String getSdkVersion() {
      return sdkVersion;
    }
  }
}
