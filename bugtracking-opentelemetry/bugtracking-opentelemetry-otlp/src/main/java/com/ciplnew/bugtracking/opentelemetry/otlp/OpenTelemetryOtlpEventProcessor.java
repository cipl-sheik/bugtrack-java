package com.ciplnew.bugtracking.opentelemetry.otlp;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanId;
import io.opentelemetry.api.trace.TraceId;
import com.ciplnew.bugtracking.Hint;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.ScopesAdapter;
import com.ciplnew.bugtracking.BugTrackEvent;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackLogEvent;
import com.ciplnew.bugtracking.BugTrackMetricsEvent;
import com.ciplnew.bugtracking.SpanContext;
import com.ciplnew.bugtracking.internal.eventprocessor.BugTrackEventProcessor;
import com.ciplnew.bugtracking.protocol.BugTrackId;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.TestOnly;

public final class OpenTelemetryOtlpEventProcessor implements BugTrackEventProcessor {

  private final @NotNull IScopes scopes;

  public OpenTelemetryOtlpEventProcessor() {
    this(ScopesAdapter.getInstance());
  }

  @TestOnly
  OpenTelemetryOtlpEventProcessor(final @NotNull IScopes scopes) {
    this.scopes = scopes;
  }

  @Override
  public @Nullable BugTrackEvent process(final @NotNull BugTrackEvent event, final @NotNull Hint hint) {
    @NotNull final Span otelSpan = Span.current();
    @NotNull final String traceId = otelSpan.getSpanContext().getTraceId();
    @NotNull final String spanId = otelSpan.getSpanContext().getSpanId();

    if (TraceId.isValid(traceId) && SpanId.isValid(spanId)) {
      final @NotNull SpanContext spanContext =
          new SpanContext(
              new BugTrackId(traceId), new com.ciplnew.bugtracking.SpanId(spanId), "opentelemetry", null, null);

      event.getContexts().setTrace(spanContext);
      scopes
          .getOptions()
          .getLogger()
          .log(
              BugTrackLevel.DEBUG,
              "Linking BugTrack event %s to span %s created via OpenTelemetry (trace %s).",
              event.getEventId(),
              spanId,
              traceId);
    } else {
      scopes
          .getOptions()
          .getLogger()
          .log(
              BugTrackLevel.DEBUG,
              "Not linking BugTrack event %s to any transaction created via OpenTelemetry as traceId %s or spanId %s are invalid.",
              event.getEventId(),
              traceId,
              spanId);
    }

    return event;
  }

  @Override
  public @Nullable BugTrackLogEvent process(@NotNull BugTrackLogEvent event) {
    @NotNull final Span otelSpan = Span.current();
    @NotNull final String traceId = otelSpan.getSpanContext().getTraceId();
    @NotNull final String spanId = otelSpan.getSpanContext().getSpanId();

    if (TraceId.isValid(traceId) && SpanId.isValid(spanId)) {
      event.setTraceId(new BugTrackId(traceId));
      event.setSpanId(new com.ciplnew.bugtracking.SpanId(spanId));
    } else {
      scopes
          .getOptions()
          .getLogger()
          .log(
              BugTrackLevel.DEBUG,
              "Not linking BugTrack event to any transaction created via OpenTelemetry as traceId %s or spanId %s are invalid.",
              traceId,
              spanId);
    }

    return event;
  }

  @Override
  public @Nullable BugTrackMetricsEvent process(
      @NotNull BugTrackMetricsEvent event, @NotNull Hint hint) {
    @NotNull final Span otelSpan = Span.current();
    @NotNull final String traceId = otelSpan.getSpanContext().getTraceId();
    @NotNull final String spanId = otelSpan.getSpanContext().getSpanId();

    if (TraceId.isValid(traceId) && SpanId.isValid(spanId)) {
      event.setTraceId(new BugTrackId(traceId));
      event.setSpanId(new com.ciplnew.bugtracking.SpanId(spanId));
    } else {
      scopes
          .getOptions()
          .getLogger()
          .log(
              BugTrackLevel.DEBUG,
              "Not linking BugTrack event to any transaction created via OpenTelemetry as traceId %s or spanId %s are invalid.",
              traceId,
              spanId);
    }

    return event;
  }

  @Override
  public @Nullable Long getOrder() {
    return 6000L;
  }
}
