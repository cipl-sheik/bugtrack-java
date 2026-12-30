package com.ciplnew.bugtracking.opentelemetry;

import io.opentelemetry.sdk.autoconfigure.spi.AutoConfigurationCustomizer;
import io.opentelemetry.sdk.autoconfigure.spi.AutoConfigurationCustomizerProvider;
import io.opentelemetry.sdk.autoconfigure.spi.ConfigProperties;
import io.opentelemetry.sdk.trace.SdkTracerProviderBuilder;
import io.opentelemetry.sdk.trace.export.BatchSpanProcessor;
import io.opentelemetry.sdk.trace.export.BatchSpanProcessorBuilder;
import com.ciplnew.bugtracking.InitPriority;
import com.ciplnew.bugtracking.BugTrack;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.internal.ManifestVersionReader;
import com.ciplnew.bugtracking.protocol.SdkVersion;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class BugTrackAutoConfigurationCustomizerProvider
    implements AutoConfigurationCustomizerProvider {

  private static final Logger logger =
      Logger.getLogger(BugTrackAutoConfigurationCustomizerProvider.class.getName());

  public static volatile boolean skipInit = false;

  @Override
  public void customize(AutoConfigurationCustomizer autoConfiguration) {
    ensureBugTrackOtelStorageIsInitialized();
    customizeOpenTelemetryDefaults();
    final @Nullable ManifestVersionReader.VersionInfoHolder versionInfoHolder =
        ManifestVersionReader.getInstance().readOpenTelemetryVersion();

    if (isBugTrackAutoInitEnabled()) {
      BugTrack.init(options -> {
        options.setEnableExternalConfiguration(true);
        options.setInitPriority(InitPriority.HIGH);
        final @Nullable SdkVersion sdkVersion = createSdkVersion(options, versionInfoHolder);
        if (sdkVersion != null) {
          options.setSdkVersion(sdkVersion);
        }
      });
    }

    autoConfiguration
        .addTracerProviderCustomizer(this::configureSdkTracerProvider)
        .addPropertiesSupplier(this::getDefaultProperties);
  }

  private static void ensureBugTrackOtelStorageIsInitialized() {
    /*
    accessing BugTrack.something will cause ScopesStorageFactory to run,
    which causes OtelContextScopesStorage.init to register BugTrackContextStorage
    as a wrapper. The wrapper can only be set until storage has been initialized by OpenTelemetry.
    */
    BugTrack.getGlobalScope();
  }

  private void customizeOpenTelemetryDefaults() {
    try {
      if (System.getProperty("otel.instrumentation.graphql.add-operation-name-to-span-name.enabled")
          == null) {
        System.setProperty(
            "otel.instrumentation.graphql.add-operation-name-to-span-name.enabled", "true");
      }
    } catch (Exception e) {
      logger.log(Level.WARNING, "Unable to change OpenTelemetry defaults for use with BugTrack.", e);
    }
  }

  private boolean isBugTrackAutoInitEnabled() {
    if (skipInit) {
      return false;
    }
    final @Nullable String bugtrackingAutoInit = System.getenv("BUGTRACK_AUTO_INIT");

    if (bugtrackingAutoInit != null) {
      return "true".equalsIgnoreCase(bugtrackingAutoInit);
    } else {
      final @Nullable String bugtrackingPropertiesFile = System.getenv("BUGTRACK_PROPERTIES_FILE");
      final @Nullable String bugtrackingDsn = System.getenv("BUGTRACK_DSN");

      return bugtrackingPropertiesFile != null || bugtrackingDsn != null;
    }
  }

  private @Nullable SdkVersion createSdkVersion(
      final @NotNull BugTrackOptions bugtrackingOptions,
      final @Nullable ManifestVersionReader.VersionInfoHolder versionInfoHolder) {
    SdkVersion sdkVersion = bugtrackingOptions.getSdkVersion();

    if (versionInfoHolder != null
        && versionInfoHolder.getSdkName() != null
        && versionInfoHolder.getSdkVersion() != null) {
      sdkVersion =
          SdkVersion.updateSdkVersion(
              sdkVersion, versionInfoHolder.getSdkName(), versionInfoHolder.getSdkVersion());
    }
    return sdkVersion;
  }

  private SdkTracerProviderBuilder configureSdkTracerProvider(
      SdkTracerProviderBuilder tracerProvider, ConfigProperties config) {
    return tracerProvider
        .setSampler(new BugTrackSampler())
        .addSpanProcessor(new OtelBugTrackSpanProcessor())
        .addSpanProcessor(createBatchSpanProcessor(config));
  }

  private BatchSpanProcessor createBatchSpanProcessor(ConfigProperties config) {
    final BatchSpanProcessorBuilder builder = BatchSpanProcessor.builder(new BugTrackSpanExporter());
    final @Nullable Duration scheduleDelay = config.getDuration("otel.bsp.schedule.delay");
    if (scheduleDelay != null) {
      builder.setScheduleDelay(scheduleDelay);
    }
    return builder.build();
  }

  private Map<String, String> getDefaultProperties() {
    Map<String, String> properties = new HashMap<>();
    properties.put("otel.propagators", "bugtracking");
    return properties;
  }
}
