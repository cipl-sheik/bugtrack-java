package com.ciplnew.bugtracking.opentelemetry;

import static com.ciplnew.bugtracking.opentelemetry.OtelInternalSpanDetectionUtil.isBugTrackRequest;

import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.context.Context;
import io.opentelemetry.sdk.trace.data.LinkData;
import io.opentelemetry.sdk.trace.samplers.Sampler;
import io.opentelemetry.sdk.trace.samplers.SamplingDecision;
import io.opentelemetry.sdk.trace.samplers.SamplingResult;
import com.ciplnew.bugtracking.Baggage;
import com.ciplnew.bugtracking.DataCategory;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.PropagationContext;
import com.ciplnew.bugtracking.SamplingContext;
import com.ciplnew.bugtracking.ScopesAdapter;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackTraceHeader;
import com.ciplnew.bugtracking.SpanId;
import com.ciplnew.bugtracking.TracesSamplingDecision;
import com.ciplnew.bugtracking.TransactionContext;
import com.ciplnew.bugtracking.clientreport.DiscardReason;
import com.ciplnew.bugtracking.protocol.BugTrackId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class BugTrackSampler implements Sampler {

  private final @NotNull BugTrackWeakSpanStorage spanStorage = BugTrackWeakSpanStorage.getInstance();
  private final @NotNull IScopes scopes;

  public BugTrackSampler(final @NotNull IScopes scopes) {
    this.scopes = scopes;
  }

  public BugTrackSampler() {
    this(ScopesAdapter.getInstance());
  }

  @Override
  public SamplingResult shouldSample(
      final @NotNull Context parentContext,
      final @NotNull String traceId,
      final @NotNull String name,
      final @NotNull SpanKind spanKind,
      final @NotNull Attributes attributes,
      final @NotNull List<LinkData> parentLinks) {
    if (isBugTrackRequest(scopes, spanKind, attributes)) {
      return SamplingResult.drop();
    }
    // note: parentLinks seems to usually be empty
    final @Nullable Span parentOtelSpan = Span.fromContextOrNull(parentContext);
    final @Nullable IOtelSpanWrapper parentBugTrackSpan =
        parentOtelSpan != null ? spanStorage.getBugTrackSpan(parentOtelSpan.getSpanContext()) : null;

    if (parentBugTrackSpan != null) {
      return copyParentBugTrackDecision(parentBugTrackSpan);
    } else {
      final @Nullable TracesSamplingDecision samplingDecision =
          OtelSamplingUtil.extractSamplingDecision(attributes);
      if (samplingDecision != null) {
        return new BugTrackSamplingResult(samplingDecision);
      } else {
        return handleRootOtelSpan(traceId, parentContext, attributes);
      }
    }
  }

  private @NotNull SamplingResult handleRootOtelSpan(
      final @NotNull String traceId,
      final @NotNull Context parentContext,
      final @NotNull Attributes attributes) {
    if (!scopes.getOptions().isTracingEnabled()) {
      return SamplingResult.create(SamplingDecision.RECORD_ONLY);
    }
    @Nullable Baggage baggage = null;
    @Nullable
    BugTrackTraceHeader bugtrackTraceHeader = parentContext.get(BugTrackOtelKeys.BUGTRACK_TRACE_KEY);
    @Nullable Baggage baggageFromContext = parentContext.get(BugTrackOtelKeys.BUGTRACK_BAGGAGE_KEY);
    if (bugtrackTraceHeader != null) {
      baggage = baggageFromContext;
    }

    // there's no way to get the span id here, so we just use a random id for sampling
    SpanId randomSpanId = new SpanId();
    final @NotNull PropagationContext propagationContext =
        bugtrackTraceHeader == null
            ? new PropagationContext(new BugTrackId(traceId), randomSpanId, null, baggage, null)
            : PropagationContext.fromHeaders(
                bugtrackTraceHeader, baggage, randomSpanId, scopes.getOptions());

    final @NotNull TransactionContext transactionContext =
        TransactionContext.fromPropagationContext(propagationContext);
    final @NotNull TracesSamplingDecision bugtrackingDecision =
        scopes
            .getOptions()
            .getInternalTracesSampler()
            .sample(
                new SamplingContext(
                    transactionContext,
                    null,
                    propagationContext.getSampleRand(),
                    toMapWithStringKeys(attributes)));

    if (!bugtrackingDecision.getSampled()) {
      scopes
          .getOptions()
          .getClientReportRecorder()
          .recordLostEvent(DiscardReason.SAMPLE_RATE, DataCategory.Transaction);
      scopes
          .getOptions()
          .getClientReportRecorder()
          .recordLostEvent(DiscardReason.SAMPLE_RATE, DataCategory.Span);
    }

    return new BugTrackSamplingResult(bugtrackingDecision);
  }

  private @NotNull BugTrackSamplingResult copyParentBugTrackDecision(
      final @NotNull IOtelSpanWrapper parentBugTrackSpan) {
    final @Nullable TracesSamplingDecision parentSamplingDecision =
        parentBugTrackSpan.getSamplingDecision();
    if (parentSamplingDecision != null) {
      if (!parentSamplingDecision.getSampled()) {
        scopes
            .getOptions()
            .getClientReportRecorder()
            .recordLostEvent(DiscardReason.SAMPLE_RATE, DataCategory.Span);
      }
      return new BugTrackSamplingResult(parentSamplingDecision);
    } else {
      scopes
          .getOptions()
          .getLogger()
          .log(
              BugTrackLevel.WARNING,
              "Encountered a missing parent sampling decision where one was expected.");
      return new BugTrackSamplingResult(new TracesSamplingDecision(true));
    }
  }

  private @NotNull Map<String, Object> toMapWithStringKeys(final @NotNull Attributes attributes) {
    final @NotNull Map<String, Object> mapWithStringKeys = new HashMap<>(attributes.size());

    if (attributes != null) {
      attributes.forEach((key, value) -> {
        if (key != null) {
          final @NotNull String stringKey = key.getKey();
          mapWithStringKeys.put(stringKey, value);
        }
      });
    }

    return mapWithStringKeys;
  }

  @Override
  public String getDescription() {
    return "BugTrackSampler";
  }
}
