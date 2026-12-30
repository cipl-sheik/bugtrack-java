package com.ciplnew.bugtracking.opentelemetry;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanId;
import io.opentelemetry.api.trace.TraceId;
import com.ciplnew.bugtracking.Hint;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.ISpan;
import com.ciplnew.bugtracking.Instrumenter;
import com.ciplnew.bugtracking.ScopesAdapter;
import com.ciplnew.bugtracking.BugTrackEvent;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.SpanContext;
import com.ciplnew.bugtracking.internal.eventprocessor.BugTrackEventProcessor;
import com.ciplnew.bugtracking.protocol.BugTrackId;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.TestOnly;

/**
 * @deprecated this is no longer needed for the latest version of our OpenTelemetry integration.
 */
@Deprecated
public final class OpenTelemetryLinkErrorEventProcessor implements BugTrackEventProcessor {

  private final @NotNull IScopes scopes;

  @SuppressWarnings("deprecation")
  private final @NotNull com.ciplnew.bugtracking.BugTrackSpanStorage spanStorage =
      com.ciplnew.bugtracking.BugTrackSpanStorage.getInstance();

  public OpenTelemetryLinkErrorEventProcessor() {
    this(ScopesAdapter.getInstance());
  }

  @TestOnly
  OpenTelemetryLinkErrorEventProcessor(final @NotNull IScopes scopes) {
    this.scopes = scopes;
  }

  @Override
  public @Nullable BugTrackEvent process(final @NotNull BugTrackEvent event, final @NotNull Hint hint) {
    final @NotNull Instrumenter instrumenter = scopes.getOptions().getInstrumenter();
    if (Instrumenter.OTEL.equals(instrumenter)) {
      @NotNull final Span otelSpan = Span.current();
      @NotNull final String traceId = otelSpan.getSpanContext().getTraceId();
      @NotNull final String spanId = otelSpan.getSpanContext().getSpanId();

      if (TraceId.isValid(traceId) && SpanId.isValid(spanId)) {
        final @Nullable ISpan bugtrackingSpan = spanStorage.get(spanId);
        if (bugtrackingSpan != null) {
          final @NotNull SpanContext bugtrackingSpanSpanContext = bugtrackingSpan.getSpanContext();
          final @NotNull String operation = bugtrackingSpanSpanContext.getOperation();
          final @Nullable com.ciplnew.bugtracking.SpanId parentSpanId = bugtrackingSpanSpanContext.getParentSpanId();
          final @NotNull SpanContext spanContext =
              new SpanContext(
                  new BugTrackId(traceId),
                  new com.ciplnew.bugtracking.SpanId(spanId),
                  operation,
                  parentSpanId,
                  null);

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
                  "Not linking BugTrack event %s to any transaction created via OpenTelemetry as none has been found for span %s (trace %s).",
                  event.getEventId(),
                  spanId,
                  traceId);
        }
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
    } else {
      scopes
          .getOptions()
          .getLogger()
          .log(
              BugTrackLevel.DEBUG,
              "Not linking BugTrack event %s to any transaction created via OpenTelemetry as instrumenter is set to %s.",
              event.getEventId(),
              instrumenter);
    }

    return event;
  }

  @Override
  public @Nullable Long getOrder() {
    return 6000L;
  }
}
