package com.ciplnew.bugtracking.appradar;

import com.ciplnew.bugtracking.BugTrackOptions;
import java.net.URI;
import java.util.Locale;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Reads AppRadar ingest settings and applies first-release defaults.
 *
 * <p>Reporting stays off when the SDK is disabled or when URL/key/DSN are missing. Missing
 * configuration never throws into the host app.
 */
public final class AppRadarConfig {
  public static final String ENV_ENABLED = "BUGTRACK_ENABLED";
  public static final String ENV_URL = "BUGTRACK_URL";
  public static final String ENV_KEY = "BUGTRACK_KEY";
  public static final String ENV_DSN = "BUGTRACK_DSN";
  public static final String ENV_ENVIRONMENT = "BUGTRACK_ENVIRONMENT";

  public static final String SDK_NAME_JAVA = "bugtrack-java";
  public static final String SDK_NAME_SPRING = "bugtrack-spring-boot";
  public static final String SDK_NAME_ANDROID = "bugtrack-android";
  public static final String SDK_VERSION = "1.0.0";

  private static volatile @Nullable String ingestUrl;
  private static volatile @Nullable String apiKey;
  private static volatile @NotNull String sdkName = SDK_NAME_JAVA;

  private AppRadarConfig() {}

  public static void apply(final @NotNull BugTrackOptions options) {
    disableUnsupportedUploads(options);

    final String enabledRaw = firstNonBlank(System.getenv(ENV_ENABLED), System.getProperty("bugtrack.enabled"));
    if (enabledRaw != null && !parseEnabled(enabledRaw)) {
      options.setEnabled(false);
      options.setDsn("");
      ingestUrl = null;
      apiKey = null;
      return;
    }

    final String url = firstNonBlank(System.getenv(ENV_URL), System.getProperty("bugtrack.url"));
    final String key = firstNonBlank(System.getenv(ENV_KEY), System.getProperty("bugtrack.key"));
    final String dsn =
        firstNonBlank(options.getDsn(), System.getenv(ENV_DSN), System.getProperty("bugtrack.dsn"));
    final String environment =
        firstNonBlank(
            options.getEnvironment(),
            System.getenv(ENV_ENVIRONMENT),
            System.getProperty("bugtrack.environment"));
    if (environment != null) {
      options.setEnvironment(environment);
    }

    String resolvedKey = key;
    String resolvedUrl = url;
    if (dsn != null) {
      final ParsedDsn parsed = parseDsn(dsn);
      if (parsed != null) {
        if (resolvedKey == null) {
          resolvedKey = parsed.apiKey;
        }
        if (resolvedUrl == null) {
          resolvedUrl = parsed.ingestUrl;
        }
      }
    }

    if (resolvedUrl != null) {
      resolvedUrl = normalizeIngestUrl(resolvedUrl);
    }

    if (resolvedUrl == null || resolvedKey == null) {
      options.setEnabled(false);
      options.setDsn("");
      ingestUrl = null;
      apiKey = null;
      return;
    }

    ingestUrl = resolvedUrl;
    apiKey = resolvedKey;
    options.setDsn(syntheticDsn(resolvedUrl, resolvedKey));
    options.setEnabled(true);
  }

  public static void disableUnsupportedUploads(final @NotNull BugTrackOptions options) {
    options.setTracesSampleRate(null);
    options.setProfilesSampleRate(null);
    options.setEnableAutoSessionTracking(false);
    options.setSendClientReports(false);
    options.setEnableSpotlight(false);
    options.getLogs().setEnabled(false);
    options.getMetrics().setEnabled(false);
    options.setMaxAttachmentSize(0);
  }

  public static @Nullable String getIngestUrl() {
    return ingestUrl;
  }

  public static @Nullable String getApiKey() {
    return apiKey;
  }

  public static void setSdkName(final @NotNull String name) {
    sdkName = name;
  }

  public static @NotNull String getSdkName() {
    return sdkName;
  }

  public static @NotNull String apiKeyFromDsn(
      final @NotNull String publicKey, final @Nullable String secretKey) {
    if (secretKey != null && !secretKey.isEmpty() && !publicKey.startsWith("btk_")) {
      return "btk_" + publicKey + "_" + secretKey;
    }
    return publicKey;
  }

  static @Nullable ParsedDsn parseDsn(final @NotNull String dsn) {
    try {
      final URI uri = URI.create(dsn.trim());
      if (uri.getScheme() == null || uri.getHost() == null || uri.getUserInfo() == null) {
        return null;
      }
      final String userInfo = uri.getUserInfo();
      final int colon = userInfo.indexOf(':');
      final String publicKey = colon < 0 ? userInfo : userInfo.substring(0, colon);
      final String secret = colon < 0 ? null : userInfo.substring(colon + 1);
      if (publicKey.isEmpty()) {
        return null;
      }
      final String apiKey = apiKeyFromDsn(publicKey, secret);
      final String port = uri.getPort() > 0 ? ":" + uri.getPort() : "";
      final String ingestUrl = uri.getScheme() + "://" + uri.getHost() + port + "/api/v1/ingest";
      return new ParsedDsn(ingestUrl, apiKey);
    } catch (final RuntimeException ignored) {
      return null;
    }
  }

  static @NotNull String normalizeIngestUrl(final @NotNull String url) {
    String trimmed = url.trim();
    while (trimmed.endsWith("/")) {
      trimmed = trimmed.substring(0, trimmed.length() - 1);
    }
    if (!trimmed.contains("/api/")) {
      trimmed = trimmed + "/api/v1/ingest";
    }
    return trimmed;
  }

  private static @NotNull String syntheticDsn(
      final @NotNull String ingestUrl, final @NotNull String key) {
    final URI uri = URI.create(ingestUrl);
    final String port = uri.getPort() > 0 ? ":" + uri.getPort() : "";
    return uri.getScheme() + "://" + key + "@" + uri.getHost() + port + "/0";
  }

  private static boolean parseEnabled(final @NotNull String raw) {
    final String value = raw.trim().toLowerCase(Locale.ROOT);
    return !(value.equals("false") || value.equals("0") || value.equals("no") || value.equals("off"));
  }

  private static @Nullable String firstNonBlank(final @Nullable String... values) {
    if (values == null) {
      return null;
    }
    for (final String value : values) {
      if (value != null && !value.trim().isEmpty()) {
        return value.trim();
      }
    }
    return null;
  }

  static final class ParsedDsn {
    final String ingestUrl;
    final String apiKey;

    ParsedDsn(final String ingestUrl, final String apiKey) {
      this.ingestUrl = ingestUrl;
      this.apiKey = apiKey;
    }
  }
}
