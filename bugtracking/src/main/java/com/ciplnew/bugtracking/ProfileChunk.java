package com.ciplnew.bugtracking;

import static com.ciplnew.bugtracking.DateUtils.doubleToBigDecimal;

import com.ciplnew.bugtracking.profilemeasurements.ProfileMeasurement;
import com.ciplnew.bugtracking.protocol.DebugMeta;
import com.ciplnew.bugtracking.protocol.SdkVersion;
import com.ciplnew.bugtracking.protocol.BugTrackId;
import com.ciplnew.bugtracking.protocol.profiling.BugTrackProfile;
import com.ciplnew.bugtracking.vendor.gson.stream.JsonToken;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@ApiStatus.Internal
public final class ProfileChunk implements JsonUnknown, JsonSerializable {
  public static final String PLATFORM_ANDROID = "android";
  public static final String PLATFORM_JAVA = "java";
  public static final String CONTENT_TYPE_PERFETTO = "application/x-perfetto-trace";

  private @Nullable DebugMeta debugMeta;
  private @NotNull BugTrackId profilerId;
  private @NotNull BugTrackId chunkId;
  private @Nullable SdkVersion clientSdk;
  private final @NotNull Map<String, ProfileMeasurement> measurements;
  private @NotNull String platform;
  private @NotNull String release;
  private @Nullable String environment;
  private @NotNull String version;
  private double timestamp;

  private @Nullable String contentType;

  private final @Nullable File traceFile;

  /** Profile trace encoded with Base64. */
  private @Nullable String sampledProfile = null;

  private @Nullable BugTrackProfile bugtrackProfile;

  private @Nullable Map<String, Object> unknown;

  public ProfileChunk() {
    this(
        BugTrackId.EMPTY_ID,
        BugTrackId.EMPTY_ID,
        null,
        new HashMap<>(),
        0.0,
        PLATFORM_ANDROID,
        BugTrackOptions.empty());
  }

  public ProfileChunk(
      final @NotNull BugTrackId profilerId,
      final @NotNull BugTrackId chunkId,
      final @Nullable File traceFile,
      final @NotNull Map<String, ProfileMeasurement> measurements,
      final @NotNull Double timestamp,
      final @NotNull String platform,
      final @NotNull BugTrackOptions options) {
    this.profilerId = profilerId;
    this.chunkId = chunkId;
    this.traceFile = traceFile;
    this.measurements = measurements;
    this.debugMeta = null;
    this.clientSdk = options.getSdkVersion();
    this.release = options.getRelease() != null ? options.getRelease() : "";
    this.environment = options.getEnvironment();
    this.platform = platform;
    this.version = "2";
    this.timestamp = timestamp;
  }

  public @NotNull Map<String, ProfileMeasurement> getMeasurements() {
    return measurements;
  }

  public @Nullable DebugMeta getDebugMeta() {
    return debugMeta;
  }

  public void setDebugMeta(final @Nullable DebugMeta debugMeta) {
    this.debugMeta = debugMeta;
  }

  public @Nullable SdkVersion getClientSdk() {
    return clientSdk;
  }

  public @NotNull BugTrackId getChunkId() {
    return chunkId;
  }

  public @Nullable String getEnvironment() {
    return environment;
  }

  @ApiStatus.Internal
  public void setEnvironment(final @Nullable String environment) {
    this.environment = environment;
  }

  public @NotNull String getPlatform() {
    return platform;
  }

  public @NotNull BugTrackId getProfilerId() {
    return profilerId;
  }

  public @NotNull String getRelease() {
    return release;
  }

  public @Nullable String getSampledProfile() {
    return sampledProfile;
  }

  public void setSampledProfile(final @Nullable String sampledProfile) {
    this.sampledProfile = sampledProfile;
  }

  public @Nullable File getTraceFile() {
    return traceFile;
  }

  public double getTimestamp() {
    return timestamp;
  }

  public @NotNull String getVersion() {
    return version;
  }

  public @Nullable String getContentType() {
    return contentType;
  }

  public @Nullable BugTrackProfile getBugTrackProfile() {
    return bugtrackProfile;
  }

  public void setBugTrackProfile(@Nullable BugTrackProfile bugtrackProfile) {
    this.bugtrackProfile = bugtrackProfile;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (!(o instanceof ProfileChunk)) return false;
    ProfileChunk that = (ProfileChunk) o;
    return Objects.equals(debugMeta, that.debugMeta)
        && Objects.equals(profilerId, that.profilerId)
        && Objects.equals(chunkId, that.chunkId)
        && Objects.equals(clientSdk, that.clientSdk)
        && Objects.equals(measurements, that.measurements)
        && Objects.equals(platform, that.platform)
        && Objects.equals(release, that.release)
        && Objects.equals(environment, that.environment)
        && Objects.equals(version, that.version)
        && Objects.equals(sampledProfile, that.sampledProfile)
        && Objects.equals(unknown, that.unknown)
        && Objects.equals(bugtrackProfile, that.bugtrackProfile);
  }

  @Override
  public int hashCode() {
    return Objects.hash(
        debugMeta,
        profilerId,
        chunkId,
        clientSdk,
        measurements,
        platform,
        release,
        environment,
        version,
        sampledProfile,
        bugtrackProfile,
        unknown);
  }

  public static final class Builder {
    private final @NotNull BugTrackId profilerId;
    private final @NotNull BugTrackId chunkId;
    private final @NotNull Map<String, ProfileMeasurement> measurements;
    private final @NotNull File traceFile;
    private final double timestamp;
    private final @NotNull String platform;
    private @Nullable String contentType;

    public Builder(
        final @NotNull BugTrackId profilerId,
        final @NotNull BugTrackId chunkId,
        final @NotNull Map<String, ProfileMeasurement> measurements,
        final @NotNull File traceFile,
        final @NotNull BugTrackDate timestamp,
        final @NotNull String platform) {
      this.profilerId = profilerId;
      this.chunkId = chunkId;
      this.measurements = new ConcurrentHashMap<>(measurements);
      this.traceFile = traceFile;
      this.timestamp = DateUtils.nanosToSeconds(timestamp.nanoTimestamp());
      this.platform = platform;
    }

    public Builder setContentType(final @Nullable String contentType) {
      this.contentType = contentType;
      return this;
    }

    public ProfileChunk build(BugTrackOptions options) {
      final ProfileChunk chunk =
          new ProfileChunk(
              profilerId, chunkId, traceFile, measurements, timestamp, platform, options);
      chunk.contentType = contentType;
      return chunk;
    }
  }

  // JsonSerializable

  public static final class JsonKeys {
    public static final String DEBUG_META = "debug_meta";
    public static final String PROFILER_ID = "profiler_id";
    public static final String CHUNK_ID = "chunk_id";
    public static final String CLIENT_SDK = "client_sdk";
    public static final String MEASUREMENTS = "measurements";
    public static final String PLATFORM = "platform";
    public static final String RELEASE = "release";
    public static final String ENVIRONMENT = "environment";
    public static final String VERSION = "version";
    public static final String SAMPLED_PROFILE = "sampled_profile";
    public static final String TIMESTAMP = "timestamp";
    public static final String BUGTRACK_PROFILE = "profile";
    public static final String CONTENT_TYPE = "content_type";
  }

  @Override
  public void serialize(final @NotNull ObjectWriter writer, final @NotNull ILogger logger)
      throws IOException {
    writer.beginObject();
    if (debugMeta != null) {
      writer.name(JsonKeys.DEBUG_META).value(logger, debugMeta);
    }
    writer.name(JsonKeys.PROFILER_ID).value(logger, profilerId);
    writer.name(JsonKeys.CHUNK_ID).value(logger, chunkId);
    if (clientSdk != null) {
      writer.name(JsonKeys.CLIENT_SDK).value(logger, clientSdk);
    }
    if (!measurements.isEmpty()) {
      // Measurements can be a very long list which will make it hard to read in logs, so we don't
      // indent it
      final String prevIndent = writer.getIndent();
      writer.setIndent("");
      writer.name(JsonKeys.MEASUREMENTS).value(logger, measurements);
      writer.setIndent(prevIndent);
    }
    writer.name(JsonKeys.PLATFORM).value(logger, platform);
    writer.name(JsonKeys.RELEASE).value(logger, release);
    if (environment != null) {
      writer.name(JsonKeys.ENVIRONMENT).value(logger, environment);
    }
    writer.name(JsonKeys.VERSION).value(logger, version);
    if (contentType != null) {
      writer.name(JsonKeys.CONTENT_TYPE).value(logger, contentType);
    }
    if (sampledProfile != null) {
      writer.name(JsonKeys.SAMPLED_PROFILE).value(logger, sampledProfile);
    }
    writer.name(JsonKeys.TIMESTAMP).value(logger, doubleToBigDecimal(timestamp));
    if (bugtrackProfile != null) {
      writer.name(JsonKeys.BUGTRACK_PROFILE).value(logger, bugtrackProfile);
    }
    if (unknown != null) {
      for (String key : unknown.keySet()) {
        Object value = unknown.get(key);
        writer.name(key).value(logger, value);
      }
    }
    writer.endObject();
  }

  @Nullable
  @Override
  public Map<String, Object> getUnknown() {
    return unknown;
  }

  @Override
  public void setUnknown(@Nullable Map<String, Object> unknown) {
    this.unknown = unknown;
  }

  public static final class Deserializer implements JsonDeserializer<ProfileChunk> {

    @Override
    public @NotNull ProfileChunk deserialize(@NotNull ObjectReader reader, @NotNull ILogger logger)
        throws Exception {
      reader.beginObject();
      ProfileChunk data = new ProfileChunk();
      Map<String, Object> unknown = null;

      while (reader.peek() == JsonToken.NAME) {
        final String nextName = reader.nextName();
        switch (nextName) {
          case JsonKeys.DEBUG_META:
            DebugMeta debugMeta = reader.nextOrNull(logger, new DebugMeta.Deserializer());
            if (debugMeta != null) {
              data.debugMeta = debugMeta;
            }
            break;
          case JsonKeys.PROFILER_ID:
            BugTrackId profilerId = reader.nextOrNull(logger, new BugTrackId.Deserializer());
            if (profilerId != null) {
              data.profilerId = profilerId;
            }
            break;
          case JsonKeys.CHUNK_ID:
            BugTrackId chunkId = reader.nextOrNull(logger, new BugTrackId.Deserializer());
            if (chunkId != null) {
              data.chunkId = chunkId;
            }
            break;
          case JsonKeys.CLIENT_SDK:
            SdkVersion clientSdk = reader.nextOrNull(logger, new SdkVersion.Deserializer());
            if (clientSdk != null) {
              data.clientSdk = clientSdk;
            }
            break;
          case JsonKeys.MEASUREMENTS:
            Map<String, ProfileMeasurement> measurements =
                reader.nextMapOrNull(logger, new ProfileMeasurement.Deserializer());
            if (measurements != null) {
              data.measurements.putAll(measurements);
            }
            break;
          case JsonKeys.PLATFORM:
            String platform = reader.nextStringOrNull();
            if (platform != null) {
              data.platform = platform;
            }
            break;
          case JsonKeys.RELEASE:
            String release = reader.nextStringOrNull();
            if (release != null) {
              data.release = release;
            }
            break;
          case JsonKeys.ENVIRONMENT:
            String environment = reader.nextStringOrNull();
            if (environment != null) {
              data.environment = environment;
            }
            break;
          case JsonKeys.VERSION:
            String version = reader.nextStringOrNull();
            if (version != null) {
              data.version = version;
            }
            break;
          case JsonKeys.SAMPLED_PROFILE:
            String sampledProfile = reader.nextStringOrNull();
            if (sampledProfile != null) {
              data.sampledProfile = sampledProfile;
            }
            break;
          case JsonKeys.TIMESTAMP:
            Double timestamp = reader.nextDoubleOrNull();
            if (timestamp != null) {
              data.timestamp = timestamp;
            }
            break;
          case JsonKeys.CONTENT_TYPE:
            String contentType = reader.nextStringOrNull();
            if (contentType != null) {
              data.contentType = contentType;
            }
            break;
          case JsonKeys.BUGTRACK_PROFILE:
            BugTrackProfile bugtrackProfile =
                reader.nextOrNull(logger, new BugTrackProfile.Deserializer());
            if (bugtrackProfile != null) {
              data.bugtrackProfile = bugtrackProfile;
            }
            break;
          default:
            if (unknown == null) {
              unknown = new ConcurrentHashMap<>();
            }
            reader.nextUnknown(logger, unknown, nextName);
            break;
        }
      }
      data.setUnknown(unknown);
      reader.endObject();
      return data;
    }
  }
}
