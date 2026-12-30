package com.ciplnew.bugtracking.opentelemetry;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import io.opentelemetry.api.trace.TraceFlags;
import io.opentelemetry.api.trace.TraceState;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.propagation.TextMapGetter;
import io.opentelemetry.context.propagation.TextMapPropagator;
import io.opentelemetry.context.propagation.TextMapSetter;
import com.ciplnew.bugtracking.Baggage;
import com.ciplnew.bugtracking.BaggageHeader;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.ISpan;
import com.ciplnew.bugtracking.ScopesAdapter;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackTraceHeader;
import com.ciplnew.bugtracking.exception.InvalidBugTrackTraceHeaderException;
import com.ciplnew.bugtracking.util.TracingUtils;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * @deprecated please use {@link OtelBugTrackPropagator} instead
 */
@Deprecated
public final class BugTrackPropagator implements TextMapPropagator {

  private static final @NotNull List<String> FIELDS =
      Arrays.asList(BugTrackTraceHeader.BUGTRACK_TRACE_HEADER, BaggageHeader.BAGGAGE_HEADER);

  @SuppressWarnings("deprecation")
  private final @NotNull com.ciplnew.bugtracking.BugTrackSpanStorage spanStorage =
      com.ciplnew.bugtracking.BugTrackSpanStorage.getInstance();

  private final @NotNull IScopes scopes;

  public BugTrackPropagator() {
    this(ScopesAdapter.getInstance());
  }

  BugTrackPropagator(final @NotNull IScopes scopes) {
    this.scopes = scopes;
  }

  @Override
  public Collection<String> fields() {
    return FIELDS;
  }

  @Override
  public <C> void inject(final Context context, final C carrier, final TextMapSetter<C> setter) {
    final @NotNull Span otelSpan = Span.fromContext(context);
    final @NotNull SpanContext otelSpanContext = otelSpan.getSpanContext();
    if (!otelSpanContext.isValid()) {
      scopes
          .getOptions()
          .getLogger()
          .log(
              BugTrackLevel.DEBUG,
              "Not injecting BugTrack tracing information for invalid OpenTelemetry span.");
      return;
    }
    final @Nullable ISpan bugtrackingSpan = spanStorage.get(otelSpanContext.getSpanId());
    if (bugtrackingSpan == null || bugtrackingSpan.isNoOp()) {
      scopes
          .getOptions()
          .getLogger()
          .log(
              BugTrackLevel.DEBUG,
              "Not injecting BugTrack tracing information for span %s as no BugTrack span has been found or it is a NoOp (trace %s). This might simply mean this is a request to BugTrack.",
              otelSpanContext.getSpanId(),
              otelSpanContext.getTraceId());
      return;
    }

    final @NotNull BugTrackTraceHeader bugtrackTraceHeader = bugtrackingSpan.toBugTrackTrace();
    setter.set(carrier, bugtrackTraceHeader.getName(), bugtrackTraceHeader.getValue());
    final @Nullable BaggageHeader baggageHeader =
        bugtrackingSpan.toBaggageHeader(Collections.emptyList());
    if (baggageHeader != null) {
      setter.set(carrier, baggageHeader.getName(), baggageHeader.getValue());
    }
  }

  @Override
  public <C> Context extract(
      final Context context, final C carrier, final TextMapGetter<C> getter) {
    final @Nullable String bugtrackingTraceString =
        getter.get(carrier, BugTrackTraceHeader.BUGTRACK_TRACE_HEADER);
    if (bugtrackingTraceString == null) {
      return context;
    }

    try {
      BugTrackTraceHeader bugtrackTraceHeader = new BugTrackTraceHeader(bugtrackingTraceString);

      final @Nullable String baggageString = getter.get(carrier, BaggageHeader.BAGGAGE_HEADER);
      Baggage baggage = Baggage.fromHeader(baggageString);
      if (!TracingUtils.shouldContinueTrace(scopes.getOptions(), baggage)) {
        scopes
            .getOptions()
            .getLogger()
            .log(
                BugTrackLevel.DEBUG, "Not continuing trace due to strict org ID validation failure.");
        return context;
      }

      SpanContext otelSpanContext =
          SpanContext.createFromRemoteParent(
              bugtrackTraceHeader.getTraceId().toString(),
              bugtrackTraceHeader.getSpanId().toString(),
              TraceFlags.getSampled(),
              TraceState.getDefault());

      @NotNull
      Context modifiedContext = context.with(BugTrackOtelKeys.BUGTRACK_TRACE_KEY, bugtrackTraceHeader);
      modifiedContext = modifiedContext.with(BugTrackOtelKeys.BUGTRACK_BAGGAGE_KEY, baggage);

      Span wrappedSpan = Span.wrap(otelSpanContext);
      modifiedContext = modifiedContext.with(wrappedSpan);

      scopes
          .getOptions()
          .getLogger()
          .log(BugTrackLevel.DEBUG, "Continuing BugTrack trace %s", bugtrackTraceHeader.getTraceId());

      return modifiedContext;
    } catch (InvalidBugTrackTraceHeaderException e) {
      scopes
          .getOptions()
          .getLogger()
          .log(
              BugTrackLevel.ERROR,
              "Unable to extract BugTrack tracing information from invalid header.",
              e);
      return context;
    }
  }
}
