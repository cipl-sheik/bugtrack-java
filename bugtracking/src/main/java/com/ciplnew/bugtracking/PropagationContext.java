package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.exception.InvalidBugTrackTraceHeaderException;
import com.ciplnew.bugtracking.protocol.BugTrackId;
import com.ciplnew.bugtracking.util.TracingUtils;
import java.util.Arrays;
import java.util.List;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@HybridSdkApi
@ApiStatus.Internal
public final class PropagationContext {

  public static PropagationContext fromHeaders(
      final @NotNull ILogger logger,
      final @Nullable String bugtrackTraceHeader,
      final @Nullable String baggageHeader,
      final @Nullable BugTrackOptions options) {
    return fromHeaders(logger, bugtrackTraceHeader, Arrays.asList(baggageHeader), options);
  }

  public static @NotNull PropagationContext fromHeaders(
      final @NotNull ILogger logger,
      final @Nullable String bugtrackTraceHeaderString,
      final @Nullable List<String> baggageHeaderStrings,
      final @Nullable BugTrackOptions options) {
    if (bugtrackTraceHeaderString == null) {
      return new PropagationContext();
    }

    try {
      final @NotNull BugTrackTraceHeader traceHeader = new BugTrackTraceHeader(bugtrackTraceHeaderString);
      final @NotNull Baggage baggage = Baggage.fromHeader(baggageHeaderStrings, logger);

      return fromHeaders(traceHeader, baggage, null, options);
    } catch (InvalidBugTrackTraceHeaderException e) {
      logger.log(BugTrackLevel.DEBUG, e, "Failed to parse BugTrack trace header: %s", e.getMessage());
      return new PropagationContext();
    }
  }

  public static @NotNull PropagationContext fromHeaders(
      final @NotNull BugTrackTraceHeader bugtrackTraceHeader,
      final @Nullable Baggage baggage,
      final @Nullable SpanId spanId,
      final @Nullable BugTrackOptions options) {
    if (options != null && !TracingUtils.shouldContinueTrace(options, baggage)) {
      options
          .getLogger()
          .log(BugTrackLevel.DEBUG, "Not continuing trace due to strict org ID validation failure.");
      return new PropagationContext();
    }

    final @NotNull SpanId spanIdToUse = spanId == null ? new SpanId() : spanId;

    return new PropagationContext(
        bugtrackTraceHeader.getTraceId(),
        spanIdToUse,
        bugtrackTraceHeader.getSpanId(),
        baggage,
        bugtrackTraceHeader.isSampled());
  }

  public static @NotNull PropagationContext fromExistingTrace(
      final @NotNull String traceId,
      final @NotNull String spanId,
      final @Nullable Double decisionSampleRate,
      final @Nullable Double decisionSampleRand) {
    return new PropagationContext(
        new BugTrackId(traceId),
        new SpanId(),
        new SpanId(spanId),
        TracingUtils.ensureBaggage(null, null, decisionSampleRate, decisionSampleRand),
        null);
  }

  private @NotNull BugTrackId traceId;
  private @NotNull SpanId spanId;
  private @Nullable SpanId parentSpanId;

  private @Nullable Boolean sampled;

  private final @NotNull Baggage baggage;

  public PropagationContext() {
    this(new BugTrackId(), new SpanId(), null, null, null);
  }

  public PropagationContext(final @NotNull PropagationContext propagationContext) {
    this(
        propagationContext.getTraceId(),
        propagationContext.getSpanId(),
        propagationContext.getParentSpanId(),
        propagationContext.getBaggage(),
        propagationContext.isSampled());
  }

  public PropagationContext(
      final @NotNull BugTrackId traceId,
      final @NotNull SpanId spanId,
      final @Nullable SpanId parentSpanId,
      final @Nullable Baggage baggage,
      final @Nullable Boolean sampled) {
    this.traceId = traceId;
    this.spanId = spanId;
    this.parentSpanId = parentSpanId;
    this.baggage = TracingUtils.ensureBaggage(baggage, sampled, null, null);
    this.sampled = sampled;
  }

  public @NotNull BugTrackId getTraceId() {
    return traceId;
  }

  public void setTraceId(final @NotNull BugTrackId traceId) {
    this.traceId = traceId;
  }

  public @NotNull SpanId getSpanId() {
    return spanId;
  }

  public void setSpanId(final @NotNull SpanId spanId) {
    this.spanId = spanId;
  }

  public @Nullable SpanId getParentSpanId() {
    return parentSpanId;
  }

  public void setParentSpanId(final @Nullable SpanId parentSpanId) {
    this.parentSpanId = parentSpanId;
  }

  public @NotNull Baggage getBaggage() {
    return baggage;
  }

  public @Nullable Boolean isSampled() {
    return sampled;
  }

  public void setSampled(final @Nullable Boolean sampled) {
    this.sampled = sampled;
  }

  public @Nullable TraceContext traceContext() {
    return baggage.toTraceContext();
  }

  public @NotNull SpanContext toSpanContext() {
    final SpanContext spanContext = new SpanContext(traceId, spanId, "default", null, null);
    spanContext.setOrigin("auto");
    return spanContext;
  }

  public @NotNull Double getSampleRand() {
    final @Nullable Double sampleRand = baggage.getSampleRand();
    // should never be null since we ensure it in ctor
    return sampleRand == null ? 0.0 : sampleRand;
  }
}
