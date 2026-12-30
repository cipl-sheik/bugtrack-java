package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.exception.BugTrackEnvelopeException;
import com.ciplnew.bugtracking.protocol.SdkVersion;
import com.ciplnew.bugtracking.protocol.BugTrackId;
import com.ciplnew.bugtracking.util.Objects;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class BugTrackEnvelope {

  // types: session_batch, session, event, attachment
  // an envelope cannot have 2 events, but eg multiple sessions
  private final @NotNull BugTrackEnvelopeHeader header;
  private final @NotNull Iterable<BugTrackEnvelopeItem> items;

  @HybridSdkApi
  @ApiStatus.Internal
  public @NotNull Iterable<BugTrackEnvelopeItem> getItems() {
    return items;
  }

  @HybridSdkApi
  @ApiStatus.Internal
  public @NotNull BugTrackEnvelopeHeader getHeader() {
    return header;
  }

  @HybridSdkApi
  @ApiStatus.Internal
  public BugTrackEnvelope(
      final @NotNull BugTrackEnvelopeHeader header,
      final @NotNull Iterable<BugTrackEnvelopeItem> items) {
    this.header = Objects.requireNonNull(header, "BugTrackEnvelopeHeader is required.");
    this.items = Objects.requireNonNull(items, "BugTrackEnvelope items are required.");
  }

  @ApiStatus.Internal
  public BugTrackEnvelope(
      final @Nullable BugTrackId eventId,
      final @Nullable SdkVersion sdkVersion,
      final @NotNull Iterable<BugTrackEnvelopeItem> items) {
    header = new BugTrackEnvelopeHeader(eventId, sdkVersion);
    this.items = Objects.requireNonNull(items, "BugTrackEnvelope items are required.");
  }

  @ApiStatus.Internal
  public BugTrackEnvelope(
      final @Nullable BugTrackId eventId,
      final @Nullable SdkVersion sdkVersion,
      final @NotNull BugTrackEnvelopeItem item) {
    Objects.requireNonNull(item, "BugTrackEnvelopeItem is required.");

    header = new BugTrackEnvelopeHeader(eventId, sdkVersion);
    final List<BugTrackEnvelopeItem> items = new ArrayList<>(1);
    items.add(item);
    this.items = items;
  }

  @ApiStatus.Internal
  public static @NotNull BugTrackEnvelope from(
      final @NotNull ISerializer serializer,
      final @NotNull Session session,
      final @Nullable SdkVersion sdkVersion)
      throws IOException {
    Objects.requireNonNull(serializer, "Serializer is required.");
    Objects.requireNonNull(session, "session is required.");

    return new BugTrackEnvelope(
        null, sdkVersion, BugTrackEnvelopeItem.fromSession(serializer, session));
  }

  @ApiStatus.Internal
  public static @NotNull BugTrackEnvelope from(
      final @NotNull ISerializer serializer,
      final @NotNull BugTrackBaseEvent event,
      final @Nullable SdkVersion sdkVersion)
      throws IOException {
    Objects.requireNonNull(serializer, "Serializer is required.");
    Objects.requireNonNull(event, "item is required.");

    return new BugTrackEnvelope(
        event.getEventId(), sdkVersion, BugTrackEnvelopeItem.fromEvent(serializer, event));
  }

  @ApiStatus.Internal
  public static @NotNull BugTrackEnvelope from(
      final @NotNull ISerializer serializer,
      final @NotNull ProfilingTraceData profilingTraceData,
      final long maxTraceFileSize,
      final @Nullable SdkVersion sdkVersion)
      throws BugTrackEnvelopeException {
    Objects.requireNonNull(serializer, "Serializer is required.");
    Objects.requireNonNull(profilingTraceData, "Profiling trace data is required.");

    return new BugTrackEnvelope(
        new BugTrackId(profilingTraceData.getProfileId()),
        sdkVersion,
        BugTrackEnvelopeItem.fromProfilingTrace(profilingTraceData, maxTraceFileSize, serializer));
  }
}
