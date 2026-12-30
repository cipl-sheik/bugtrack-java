package com.ciplnew.bugtracking.opentelemetry;

import static com.ciplnew.bugtracking.opentelemetry.InternalSemanticAttributes.IS_REMOTE_PARENT;
import static com.ciplnew.bugtracking.opentelemetry.BugTrackOtelKeys.BUGTRACK_SCOPES_KEY;

import io.opentelemetry.api.trace.SpanContext;
import io.opentelemetry.context.Context;
import io.opentelemetry.sdk.trace.ReadWriteSpan;
import io.opentelemetry.sdk.trace.ReadableSpan;
import io.opentelemetry.sdk.trace.SpanProcessor;
import io.opentelemetry.sdk.trace.data.EventData;
import io.opentelemetry.sdk.trace.data.ExceptionEventData;
import io.opentelemetry.sdk.trace.data.SpanData;
import com.ciplnew.bugtracking.Baggage;
import com.ciplnew.bugtracking.DateUtils;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.ProfileLifecycle;
import com.ciplnew.bugtracking.PropagationContext;
import com.ciplnew.bugtracking.ScopesAdapter;
import com.ciplnew.bugtracking.BugTrack;
import com.ciplnew.bugtracking.BugTrackDate;
import com.ciplnew.bugtracking.BugTrackEvent;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackLongDate;
import com.ciplnew.bugtracking.BugTrackTraceHeader;
import com.ciplnew.bugtracking.SpanId;
import com.ciplnew.bugtracking.TracesSamplingDecision;
import com.ciplnew.bugtracking.exception.ExceptionMechanismException;
import com.ciplnew.bugtracking.protocol.Mechanism;
import com.ciplnew.bugtracking.protocol.BugTrackId;
import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class OtelBugTrackSpanProcessor implements SpanProcessor {
  private final @NotNull BugTrackWeakSpanStorage spanStorage = BugTrackWeakSpanStorage.getInstance();
  private final @NotNull IScopes scopes;

  public OtelBugTrackSpanProcessor() {
    this(ScopesAdapter.getInstance());
  }

  OtelBugTrackSpanProcessor(final @NotNull IScopes scopes) {
    this.scopes = scopes;
  }

  @Override
  public void onStart(final @NotNull Context parentContext, final @NotNull ReadWriteSpan otelSpan) {
    if (!ensurePrerequisites(otelSpan)) {
      return;
    }

    final @NotNull IScopes scopes = forkScopes(parentContext, otelSpan.toSpanData());

    final @Nullable IOtelSpanWrapper bugtrackingParentSpan =
        spanStorage.getBugTrackSpan(otelSpan.getParentSpanContext());
    @Nullable
    TracesSamplingDecision samplingDecision =
        OtelSamplingUtil.extractSamplingDecision(otelSpan.toSpanData().getAttributes());
    @Nullable Baggage baggage = null;
    @Nullable SpanId bugtrackingParentSpanId = null;
    otelSpan.setAttribute(IS_REMOTE_PARENT, otelSpan.getParentSpanContext().isRemote());
    if (bugtrackingParentSpan == null) {
      final @NotNull String traceId = otelSpan.getSpanContext().getTraceId();
      final @NotNull String spanId = otelSpan.getSpanContext().getSpanId();
      final @NotNull SpanId bugtrackingSpanId = new SpanId(spanId);
      final @NotNull String parentSpanId = otelSpan.getParentSpanContext().getSpanId();
      bugtrackingParentSpanId =
          io.opentelemetry.api.trace.SpanId.isValid(parentSpanId) ? new SpanId(parentSpanId) : null;

      @Nullable
      BugTrackTraceHeader bugtrackTraceHeader = parentContext.get(BugTrackOtelKeys.BUGTRACK_TRACE_KEY);
      @Nullable Baggage baggageFromContext = parentContext.get(BugTrackOtelKeys.BUGTRACK_BAGGAGE_KEY);
      if (bugtrackTraceHeader != null) {
        baggage = baggageFromContext;
      }

      final @Nullable String baggageString =
          otelSpan.getAttribute(InternalSemanticAttributes.BAGGAGE);
      if (baggageString != null) {
        baggage = Baggage.fromHeader(baggageString);
      }

      final @Nullable Boolean sampled = isSampled(otelSpan, samplingDecision);

      if (Boolean.TRUE.equals(sampled) && isRootSpan(otelSpan.toSpanData())) {
        if (scopes.getOptions().isContinuousProfilingEnabled()
            && scopes.getOptions().getProfileLifecycle() == ProfileLifecycle.TRACE) {
          scopes
              .getOptions()
              .getContinuousProfiler()
              .startProfiler(
                  ProfileLifecycle.TRACE, scopes.getOptions().getInternalTracesSampler());
        }
      }

      final @NotNull PropagationContext propagationContext =
          new PropagationContext(
              new BugTrackId(traceId), bugtrackingSpanId, bugtrackingParentSpanId, baggage, sampled);

      baggage = propagationContext.getBaggage();
      baggage.setValuesFromSamplingDecision(samplingDecision);

      updatePropagationContext(scopes, propagationContext);
    }

    final @NotNull SpanContext spanContext = otelSpan.getSpanContext();
    final @NotNull BugTrackDate startTimestamp =
        new BugTrackLongDate(otelSpan.toSpanData().getStartEpochNanos());
    final @NotNull IOtelSpanWrapper bugtrackingSpan =
        new OtelSpanWrapper(
            otelSpan,
            scopes,
            startTimestamp,
            samplingDecision,
            bugtrackingParentSpan,
            bugtrackingParentSpanId,
            baggage);
    bugtrackingSpan.getSpanContext().setOrigin(BugTrackSpanExporter.TRACE_ORIGIN);
    bugtrackingSpan
        .getSpanContext()
        .setProfilerId(scopes.getOptions().getContinuousProfiler().getProfilerId());
    spanStorage.storeBugTrackSpan(spanContext, bugtrackingSpan);
  }

  private IScopes forkScopes(final @NotNull Context context, final @NotNull SpanData span) {
    final @Nullable IScopes scopesFromContext = context.get(BUGTRACK_SCOPES_KEY);
    if (scopesFromContext == null || scopesFromContext.isNoOp()) {
      return BugTrack.forkedRootScopes("spanprocessor.new");
    }
    if (isRootSpan(span)) {
      return scopesFromContext.forkedScopes("spanprocessor.rootspan");
    }

    return scopesFromContext.forkedCurrentScope("spanprocessor.nonrootspan");
  }

  private boolean isRootSpan(SpanData otelSpan) {
    return !otelSpan.getParentSpanContext().isValid() || otelSpan.getParentSpanContext().isRemote();
  }

  private @Nullable Boolean isSampled(
      final @NotNull ReadWriteSpan otelSpan,
      final @Nullable TracesSamplingDecision samplingDecision) {
    if (samplingDecision != null) {
      return samplingDecision.getSampled();
    }

    if (otelSpan.getSpanContext().isSampled()) {
      return true;
    }

    // tracing without performance
    return null;
  }

  private static void updatePropagationContext(
      IScopes scopes, PropagationContext propagationContext) {
    scopes.configureScope(scope -> {
      scope.withPropagationContext(oldPropagationContext -> {
        scope.setPropagationContext(propagationContext);
      });
    });
  }

  @Override
  public boolean isStartRequired() {
    return true;
  }

  @Override
  public void onEnd(final @NotNull ReadableSpan spanBeingEnded) {
    final @Nullable IOtelSpanWrapper bugtrackingSpan =
        spanStorage.getBugTrackSpan(spanBeingEnded.getSpanContext());

    if (isRootSpan(spanBeingEnded.toSpanData())
        && scopes.getOptions().isContinuousProfilingEnabled()
        && scopes.getOptions().getProfileLifecycle() == ProfileLifecycle.TRACE) {
      scopes.getOptions().getContinuousProfiler().stopProfiler(ProfileLifecycle.TRACE);
    }

    if (bugtrackingSpan != null) {
      final @NotNull BugTrackDate finishDate =
          new BugTrackLongDate(spanBeingEnded.toSpanData().getEndEpochNanos());
      bugtrackingSpan.updateEndDate(finishDate);

      maybeCaptureSpanEventsAsExceptions(spanBeingEnded, bugtrackingSpan);
    }
  }

  private void maybeCaptureSpanEventsAsExceptions(
      final @NotNull ReadableSpan spanBeingEnded, final @NotNull IOtelSpanWrapper bugtrackingSpan) {
    final @NotNull IScopes spanScopes = bugtrackingSpan.getScopes();
    if (spanScopes.getOptions().isCaptureOpenTelemetryEvents()) {
      final @NotNull List<EventData> events = spanBeingEnded.toSpanData().getEvents();
      for (EventData event : events) {
        if (event instanceof ExceptionEventData) {
          final @NotNull ExceptionEventData exceptionEvent = (ExceptionEventData) event;
          captureException(spanScopes, exceptionEvent, bugtrackingSpan);
        }
      }
    }
  }

  private void captureException(
      final @NotNull IScopes scopes,
      final @NotNull ExceptionEventData exceptionEvent,
      final @NotNull IOtelSpanWrapper bugtrackingSpan) {
    final @NotNull Throwable exception = exceptionEvent.getException();
    final Mechanism mechanism = new Mechanism();
    mechanism.setType("OpenTelemetrySpanEvent");
    mechanism.setHandled(true);
    // This is potentially the wrong Thread as it's the current thread meaning the thread where
    // the span is being ended on. This may not match the thread where the exception occurred.
    final Throwable mechanismException =
        new ExceptionMechanismException(mechanism, exception, Thread.currentThread());

    final BugTrackEvent event = new BugTrackEvent(mechanismException);
    event.setTimestamp(DateUtils.nanosToDate(exceptionEvent.getEpochNanos()));
    event.setLevel(BugTrackLevel.ERROR);
    event.getContexts().setTrace(bugtrackingSpan.getSpanContext());

    scopes.captureEvent(event);
  }

  @Override
  public boolean isEndRequired() {
    return true;
  }

  private boolean ensurePrerequisites(final @NotNull ReadableSpan otelSpan) {
    if (!hasBugTrackBeenInitialized()) {
      scopes
          .getOptions()
          .getLogger()
          .log(
              BugTrackLevel.DEBUG,
              "Not forwarding OpenTelemetry span to BugTrack as BugTrack has not yet been initialized.");
      return false;
    }

    final @NotNull SpanContext otelSpanContext = otelSpan.getSpanContext();
    if (!otelSpanContext.isValid()) {
      scopes
          .getOptions()
          .getLogger()
          .log(
              BugTrackLevel.DEBUG,
              "Not forwarding OpenTelemetry span to BugTrack as the span is invalid.");
      return false;
    }

    return true;
  }

  private boolean hasBugTrackBeenInitialized() {
    return scopes.isEnabled();
  }
}
