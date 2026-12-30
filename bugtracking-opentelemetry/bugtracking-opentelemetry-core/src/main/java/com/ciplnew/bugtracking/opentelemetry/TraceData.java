package com.ciplnew.bugtracking.opentelemetry;

import com.ciplnew.bugtracking.Baggage;
import com.ciplnew.bugtracking.BugTrackTraceHeader;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@Deprecated
@ApiStatus.Internal
public final class TraceData {

  private final @NotNull String traceId;
  private final @NotNull String spanId;
  private final @Nullable String parentSpanId;
  private final @Nullable BugTrackTraceHeader bugtrackTraceHeader;
  private final @Nullable Baggage baggage;

  public TraceData(
      @NotNull final String traceId,
      @NotNull final String spanId,
      @Nullable final String parentSpanId,
      @Nullable final BugTrackTraceHeader bugtrackTraceHeader,
      @Nullable final Baggage baggage) {
    this.traceId = traceId;
    this.spanId = spanId;
    this.parentSpanId = parentSpanId;
    this.bugtrackTraceHeader = bugtrackTraceHeader;
    this.baggage = baggage;
  }

  public @NotNull String getTraceId() {
    return traceId;
  }

  public @NotNull String getSpanId() {
    return spanId;
  }

  public @Nullable String getParentSpanId() {
    return parentSpanId;
  }

  public @Nullable BugTrackTraceHeader getBugTrackTraceHeader() {
    return bugtrackTraceHeader;
  }

  public @Nullable Baggage getBaggage() {
    return baggage;
  }
}
