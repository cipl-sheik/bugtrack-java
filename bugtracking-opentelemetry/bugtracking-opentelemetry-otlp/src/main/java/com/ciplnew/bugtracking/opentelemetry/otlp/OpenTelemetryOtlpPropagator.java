package com.ciplnew.bugtracking.opentelemetry.otlp;

import static com.ciplnew.bugtracking.BugTrackTraceHeader.BUGTRACK_TRACE_HEADER;

import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import io.opentelemetry.api.trace.TraceFlags;
import io.opentelemetry.api.trace.TraceState;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.ContextKey;
import io.opentelemetry.context.propagation.TextMapGetter;
import io.opentelemetry.context.propagation.TextMapPropagator;
import io.opentelemetry.context.propagation.TextMapSetter;
import io.opentelemetry.sdk.trace.ReadableSpan;
import io.opentelemetry.semconv.ServerAttributes;
import io.opentelemetry.semconv.UrlAttributes;
import com.ciplnew.bugtracking.Baggage;
import com.ciplnew.bugtracking.BaggageHeader;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.ScopesAdapter;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.BugTrackTraceHeader;
import com.ciplnew.bugtracking.exception.InvalidBugTrackTraceHeaderException;
import com.ciplnew.bugtracking.util.PropagationTargetsUtils;
import com.ciplnew.bugtracking.util.TracingUtils;
import java.net.URL;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class OpenTelemetryOtlpPropagator implements TextMapPropagator {

  private static final @NotNull List<String> FIELDS =
      Arrays.asList(BUGTRACK_TRACE_HEADER, BaggageHeader.BAGGAGE_HEADER);

  public static final @NotNull ContextKey<Baggage> BUGTRACK_BAGGAGE_KEY =
      ContextKey.named("bugtracking.baggage");
  private final @NotNull IScopes scopes;

  public OpenTelemetryOtlpPropagator() {
    this(ScopesAdapter.getInstance());
  }

  OpenTelemetryOtlpPropagator(final @NotNull IScopes scopes) {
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

    if (!shouldInjectTracingHeaders(otelSpan)) {
      return;
    }

    setter.set(
        carrier,
        BUGTRACK_TRACE_HEADER,
        otelSpanContext.getTraceId()
            + "-"
            + otelSpanContext.getSpanId()
            + "-"
            + (otelSpanContext.isSampled() ? "1" : "0"));

    final @Nullable Baggage baggage = context.get(BUGTRACK_BAGGAGE_KEY);
    if (baggage != null) {
      setter.set(carrier, BaggageHeader.BAGGAGE_HEADER, baggage.toHeaderString(null));
    }
  }

  private boolean shouldInjectTracingHeaders(final @NotNull Span otelSpan) {
    final @NotNull BugTrackOptions options = scopes.getOptions();
    final @Nullable String url = extractUrl(otelSpan, options);

    return url == null
        || PropagationTargetsUtils.contain(options.getTracePropagationTargets(), url);
  }

  private @Nullable String extractUrl(
      final @NotNull Span otelSpan, final @NotNull BugTrackOptions options) {
    if (!(otelSpan instanceof ReadableSpan)) {
      return null;
    }

    final @NotNull Attributes attributes = ((ReadableSpan) otelSpan).getAttributes();
    final @Nullable String urlFull = attributes.get(UrlAttributes.URL_FULL);
    if (urlFull != null) {
      return urlFull;
    }

    final @Nullable String scheme = attributes.get(UrlAttributes.URL_SCHEME);
    final @Nullable String serverAddress = attributes.get(ServerAttributes.SERVER_ADDRESS);
    final @Nullable Long serverPort = attributes.get(ServerAttributes.SERVER_PORT);
    final @Nullable String path = attributes.get(UrlAttributes.URL_PATH);

    if (scheme == null || serverAddress == null) {
      return null;
    }

    try {
      final @NotNull String pathToUse = path == null ? "" : path;
      if (serverPort == null) {
        return new URL(scheme, serverAddress, pathToUse).toString();
      } else {
        return new URL(scheme, serverAddress, serverPort.intValue(), pathToUse).toString();
      }
    } catch (Throwable t) {
      options
          .getLogger()
          .log(BugTrackLevel.WARNING, "Unable to combine URL span attributes into one.", t);
      return null;
    }
  }

  @Override
  public <C> Context extract(
      final Context context, final C carrier, final TextMapGetter<C> getter) {
    final @Nullable String bugtrackingTraceString = getter.get(carrier, BUGTRACK_TRACE_HEADER);
    if (bugtrackingTraceString == null) {
      return context;
    }

    try {
      BugTrackTraceHeader bugtrackTraceHeader = new BugTrackTraceHeader(bugtrackingTraceString);

      final @Nullable String baggageString = getter.get(carrier, BaggageHeader.BAGGAGE_HEADER);
      final @Nullable Baggage baggage =
          baggageString == null ? null : Baggage.fromHeader(baggageString);
      if (!TracingUtils.shouldContinueTrace(scopes.getOptions(), baggage)) {
        scopes
            .getOptions()
            .getLogger()
            .log(
                BugTrackLevel.DEBUG, "Not continuing trace due to strict org ID validation failure.");
        return context;
      }
      final @NotNull TraceState traceState = TraceState.getDefault();

      final @NotNull TraceFlags traceFlags =
          Boolean.FALSE.equals(bugtrackTraceHeader.isSampled())
              ? TraceFlags.getDefault()
              : TraceFlags.getSampled();

      SpanContext otelSpanContext =
          SpanContext.createFromRemoteParent(
              bugtrackTraceHeader.getTraceId().toString(),
              bugtrackTraceHeader.getSpanId().toString(),
              traceFlags,
              traceState);

      Span wrappedSpan = Span.wrap(otelSpanContext);

      @NotNull Context modifiedContext = context.with(wrappedSpan);
      if (baggage != null) {
        modifiedContext = modifiedContext.with(BUGTRACK_BAGGAGE_KEY, baggage);
      }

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
