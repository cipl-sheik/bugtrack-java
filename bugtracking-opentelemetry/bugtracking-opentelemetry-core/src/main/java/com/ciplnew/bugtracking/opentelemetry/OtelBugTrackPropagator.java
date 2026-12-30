package com.ciplnew.bugtracking.opentelemetry;

import io.opentelemetry.api.common.Attributes;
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
import com.ciplnew.bugtracking.ScopesAdapter;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.BugTrackTraceHeader;
import com.ciplnew.bugtracking.exception.InvalidBugTrackTraceHeaderException;
import com.ciplnew.bugtracking.util.TracingUtils;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class OtelBugTrackPropagator implements TextMapPropagator {

  private static final @NotNull List<String> FIELDS =
      Arrays.asList(BugTrackTraceHeader.BUGTRACK_TRACE_HEADER, BaggageHeader.BAGGAGE_HEADER);
  private final @NotNull BugTrackWeakSpanStorage spanStorage = BugTrackWeakSpanStorage.getInstance();
  private final @NotNull IScopes scopes;
  private final @NotNull OpenTelemetryAttributesExtractor attributesExtractor =
      new OpenTelemetryAttributesExtractor();

  public OtelBugTrackPropagator() {
    this(ScopesAdapter.getInstance());
  }

  OtelBugTrackPropagator(final @NotNull IScopes scopes) {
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

    final @Nullable IOtelSpanWrapper bugtrackingSpan = spanStorage.getBugTrackSpan(otelSpanContext);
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

    final @Nullable String url = getUrl(bugtrackingSpan, scopes.getOptions());
    final @Nullable TracingUtils.TracingHeaders tracingHeaders =
        url == null
            ? TracingUtils.trace(scopes, Collections.emptyList(), bugtrackingSpan)
            : TracingUtils.traceIfAllowed(scopes, url, Collections.emptyList(), bugtrackingSpan);

    if (tracingHeaders != null) {
      final @NotNull BugTrackTraceHeader bugtrackTraceHeader = tracingHeaders.getBugTrackTraceHeader();
      setter.set(carrier, bugtrackTraceHeader.getName(), bugtrackTraceHeader.getValue());
      final @Nullable BaggageHeader baggageHeader = tracingHeaders.getBaggageHeader();
      if (baggageHeader != null) {
        setter.set(carrier, baggageHeader.getName(), baggageHeader.getValue());
      }
    }
  }

  private @Nullable String getUrl(
      final @NotNull IOtelSpanWrapper bugtrackingSpan, final @NotNull BugTrackOptions options) {
    final @Nullable Attributes attributes = bugtrackingSpan.getOpenTelemetrySpanAttributes();
    if (attributes == null) {
      return null;
    }
    return attributesExtractor.extractUrl(attributes, options);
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
      final Baggage baggage = Baggage.fromHeader(baggageString);
      if (!TracingUtils.shouldContinueTrace(scopes.getOptions(), baggage)) {
        scopes
            .getOptions()
            .getLogger()
            .log(
                BugTrackLevel.DEBUG, "Not continuing trace due to strict org ID validation failure.");
        return context;
      }
      final @NotNull TraceState traceState = TraceState.getDefault();

      SpanContext otelSpanContext =
          SpanContext.createFromRemoteParent(
              bugtrackTraceHeader.getTraceId().toString(),
              bugtrackTraceHeader.getSpanId().toString(),
              TraceFlags.getSampled(),
              traceState);

      Span wrappedSpan = Span.wrap(otelSpanContext);

      final @NotNull Context modifiedContext =
          context
              .with(wrappedSpan)
              .with(BugTrackOtelKeys.BUGTRACK_TRACE_KEY, bugtrackTraceHeader)
              .with(BugTrackOtelKeys.BUGTRACK_BAGGAGE_KEY, baggage);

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
