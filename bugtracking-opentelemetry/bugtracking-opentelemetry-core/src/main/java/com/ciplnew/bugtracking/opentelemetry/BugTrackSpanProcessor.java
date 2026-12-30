package com.ciplnew.bugtracking.opentelemetry;

import static com.ciplnew.bugtracking.TransactionContext.DEFAULT_TRANSACTION_NAME;

import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.trace.SpanContext;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.context.Context;
import io.opentelemetry.sdk.trace.ReadWriteSpan;
import io.opentelemetry.sdk.trace.ReadableSpan;
import io.opentelemetry.sdk.trace.SpanProcessor;
import io.opentelemetry.sdk.trace.data.SpanData;
import io.opentelemetry.sdk.trace.data.StatusData;
import io.opentelemetry.semconv.HttpAttributes;
import io.opentelemetry.semconv.UrlAttributes;
import com.ciplnew.bugtracking.Baggage;
import com.ciplnew.bugtracking.DsnUtil;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.ISpan;
import com.ciplnew.bugtracking.ITransaction;
import com.ciplnew.bugtracking.Instrumenter;
import com.ciplnew.bugtracking.PropagationContext;
import com.ciplnew.bugtracking.ScopesAdapter;
import com.ciplnew.bugtracking.BugTrackDate;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackLongDate;
import com.ciplnew.bugtracking.BugTrackTraceHeader;
import com.ciplnew.bugtracking.SpanId;
import com.ciplnew.bugtracking.SpanOptions;
import com.ciplnew.bugtracking.SpanStatus;
import com.ciplnew.bugtracking.TransactionContext;
import com.ciplnew.bugtracking.TransactionOptions;
import com.ciplnew.bugtracking.protocol.BugTrackId;
import com.ciplnew.bugtracking.protocol.TransactionNameSource;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * @deprecated please use {@link OtelBugTrackSpanProcessor} instead.
 */
@Deprecated
public final class BugTrackSpanProcessor implements SpanProcessor {

  private static final String TRACE_ORIGN = "auto.otel";

  private final @NotNull List<SpanKind> spanKindsConsideredForBugTrackRequests =
      Arrays.asList(SpanKind.CLIENT, SpanKind.INTERNAL);
  private final @NotNull SpanDescriptionExtractor spanDescriptionExtractor =
      new SpanDescriptionExtractor();

  @SuppressWarnings("deprecation")
  private final @NotNull com.ciplnew.bugtracking.BugTrackSpanStorage spanStorage =
      com.ciplnew.bugtracking.BugTrackSpanStorage.getInstance();

  private final @NotNull IScopes scopes;

  public BugTrackSpanProcessor() {
    this(ScopesAdapter.getInstance());
  }

  BugTrackSpanProcessor(final @NotNull IScopes scopes) {
    this.scopes = scopes;
  }

  @Override
  public void onStart(final @NotNull Context parentContext, final @NotNull ReadWriteSpan otelSpan) {
    if (!ensurePrerequisites(otelSpan)) {
      return;
    }

    final @NotNull TraceData traceData = getTraceData(otelSpan, parentContext);

    if (isBugTrackRequest(otelSpan)) {
      scopes
          .getOptions()
          .getLogger()
          .log(
              BugTrackLevel.DEBUG,
              "Not forwarding OpenTelemetry span %s to BugTrack as this looks like a span for a request to BugTrack (trace %s).",
              traceData.getSpanId(),
              traceData.getTraceId());
      return;
    }
    final @Nullable ISpan bugtrackingParentSpan =
        traceData.getParentSpanId() == null ? null : spanStorage.get(traceData.getParentSpanId());

    if (bugtrackingParentSpan != null) {
      scopes
          .getOptions()
          .getLogger()
          .log(
              BugTrackLevel.DEBUG,
              "Creating BugTrack child span for OpenTelemetry span %s (trace %s). Parent span is %s.",
              traceData.getSpanId(),
              traceData.getTraceId(),
              traceData.getParentSpanId());
      final @NotNull BugTrackDate startDate =
          new BugTrackLongDate(otelSpan.toSpanData().getStartEpochNanos());
      final @NotNull SpanOptions spanOptions = new SpanOptions();
      spanOptions.setOrigin(TRACE_ORIGN);
      final @NotNull ISpan bugtrackingChildSpan =
          bugtrackingParentSpan.startChild(
              otelSpan.getName(), otelSpan.getName(), startDate, Instrumenter.OTEL, spanOptions);
      spanStorage.store(traceData.getSpanId(), bugtrackingChildSpan);
    } else {
      scopes
          .getOptions()
          .getLogger()
          .log(
              BugTrackLevel.DEBUG,
              "Creating BugTrack transaction for OpenTelemetry span %s (trace %s).",
              traceData.getSpanId(),
              traceData.getTraceId());
      final @NotNull String transactionName = otelSpan.getName();
      final @NotNull TransactionNameSource transactionNameSource = TransactionNameSource.CUSTOM;
      final @Nullable String op = otelSpan.getName();
      final SpanId spanId = new SpanId(traceData.getSpanId());

      final @NotNull TransactionContext transactionContext =
          traceData.getBugTrackTraceHeader() == null
              ? new TransactionContext(
                  new BugTrackId(traceData.getTraceId()), spanId, null, null, null)
              : TransactionContext.fromPropagationContext(
                  PropagationContext.fromHeaders(
                      traceData.getBugTrackTraceHeader(),
                      traceData.getBaggage(),
                      spanId,
                      scopes.getOptions()));
      transactionContext.setName(transactionName);
      transactionContext.setTransactionNameSource(transactionNameSource);
      transactionContext.setOperation(op);
      transactionContext.setInstrumenter(Instrumenter.OTEL);

      TransactionOptions transactionOptions = new TransactionOptions();
      transactionOptions.setStartTimestamp(
          new BugTrackLongDate(otelSpan.toSpanData().getStartEpochNanos()));
      transactionOptions.setOrigin(TRACE_ORIGN);

      ISpan bugtrackingTransaction = scopes.startTransaction(transactionContext, transactionOptions);
      spanStorage.store(traceData.getSpanId(), bugtrackingTransaction);
    }
  }

  @Override
  public boolean isStartRequired() {
    return true;
  }

  @Override
  public void onEnd(final @NotNull ReadableSpan otelSpan) {
    if (!ensurePrerequisites(otelSpan)) {
      return;
    }

    final @NotNull TraceData traceData = getTraceData(otelSpan, null);
    final @Nullable ISpan bugtrackingSpan = spanStorage.removeAndGet(traceData.getSpanId());

    if (bugtrackingSpan == null) {
      scopes
          .getOptions()
          .getLogger()
          .log(
              BugTrackLevel.DEBUG,
              "Unable to find BugTrack span for OpenTelemetry span %s (trace %s). This may simply mean it is a BugTrack request.",
              traceData.getSpanId(),
              traceData.getTraceId());
      return;
    }

    if (isBugTrackRequest(otelSpan)) {
      scopes
          .getOptions()
          .getLogger()
          .log(
              BugTrackLevel.DEBUG,
              "Not forwarding OpenTelemetry span %s to BugTrack as this looks like a span for a request to BugTrack (trace %s).",
              traceData.getSpanId(),
              traceData.getTraceId());
      return;
    }

    if (bugtrackingSpan instanceof ITransaction) {
      final @NotNull ITransaction bugtrackingTransaction = (ITransaction) bugtrackingSpan;
      updateTransactionWithOtelData(bugtrackingTransaction, otelSpan);
      scopes
          .getOptions()
          .getLogger()
          .log(
              BugTrackLevel.DEBUG,
              "Finishing BugTrack transaction %s for OpenTelemetry span %s (trace %s).",
              bugtrackingTransaction.getEventId(),
              traceData.getSpanId(),
              traceData.getTraceId());
    } else {
      updateSpanWithOtelData(bugtrackingSpan, otelSpan);
      scopes
          .getOptions()
          .getLogger()
          .log(
              BugTrackLevel.DEBUG,
              "Finishing BugTrack span for OpenTelemetry span %s (trace %s). Parent span is %s.",
              traceData.getSpanId(),
              traceData.getTraceId(),
              traceData.getParentSpanId());
    }

    final @NotNull SpanStatus bugtrackingStatus = mapOtelStatus(otelSpan);
    final @NotNull BugTrackDate endTimestamp =
        new BugTrackLongDate(otelSpan.toSpanData().getEndEpochNanos());
    bugtrackingSpan.finish(bugtrackingStatus, endTimestamp);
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

    final @NotNull Instrumenter instrumenter = scopes.getOptions().getInstrumenter();
    if (!Instrumenter.OTEL.equals(instrumenter)) {
      scopes
          .getOptions()
          .getLogger()
          .log(
              BugTrackLevel.DEBUG,
              "Not forwarding OpenTelemetry span to BugTrack as instrumenter has been set to %s.",
              instrumenter);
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

  @SuppressWarnings("deprecation")
  private boolean isBugTrackRequest(final @NotNull ReadableSpan otelSpan) {
    final @NotNull SpanKind kind = otelSpan.getKind();
    if (!spanKindsConsideredForBugTrackRequests.contains(kind)) {
      return false;
    }

    final @Nullable String httpUrl = otelSpan.getAttribute(UrlAttributes.URL_FULL);
    return DsnUtil.urlContainsDsnHost(scopes.getOptions(), httpUrl);
  }

  private @NotNull TraceData getTraceData(
      final @NotNull ReadableSpan otelSpan, final @Nullable Context parentContext) {
    final @NotNull SpanContext otelSpanContext = otelSpan.getSpanContext();
    final @NotNull String otelSpanId = otelSpanContext.getSpanId();
    final @NotNull String otelParentSpanIdMaybeInvalid =
        otelSpan.getParentSpanContext().getSpanId();
    final @NotNull String otelTraceId = otelSpanContext.getTraceId();
    final @Nullable String otelParentSpanId =
        io.opentelemetry.api.trace.SpanId.isValid(otelParentSpanIdMaybeInvalid)
            ? otelParentSpanIdMaybeInvalid
            : null;

    @Nullable BugTrackTraceHeader bugtrackTraceHeader = null;
    @Nullable Baggage baggage = null;

    if (parentContext != null) {
      bugtrackTraceHeader = parentContext.get(BugTrackOtelKeys.BUGTRACK_TRACE_KEY);
      if (bugtrackTraceHeader != null) {
        baggage = parentContext.get(BugTrackOtelKeys.BUGTRACK_BAGGAGE_KEY);
      }
    }

    return new TraceData(otelTraceId, otelSpanId, otelParentSpanId, bugtrackTraceHeader, baggage);
  }

  private void updateTransactionWithOtelData(
      final @NotNull ITransaction bugtrackingTransaction, final @NotNull ReadableSpan otelSpan) {
    final @NotNull OtelSpanInfo otelSpanInfo =
        spanDescriptionExtractor.extractSpanInfo(otelSpan.toSpanData(), null, scopes.getOptions());
    bugtrackingTransaction.setOperation(otelSpanInfo.getOp());
    String transactionName = otelSpanInfo.getDescription();
    bugtrackingTransaction.setName(
        transactionName == null ? DEFAULT_TRANSACTION_NAME : transactionName,
        otelSpanInfo.getTransactionNameSource());

    final @NotNull Map<String, Object> otelContext = toOtelContext(otelSpan);
    bugtrackingTransaction.setContext("otel", otelContext);
  }

  private @NotNull Map<String, Object> toOtelContext(final @NotNull ReadableSpan otelSpan) {
    final @NotNull SpanData spanData = otelSpan.toSpanData();
    final @NotNull Map<String, Object> context = new HashMap<>();

    context.put("attributes", toMapWithStringKeys(spanData.getAttributes()));
    context.put("resource", toMapWithStringKeys(spanData.getResource().getAttributes()));

    return context;
  }

  private void updateSpanWithOtelData(
      final @NotNull ISpan bugtrackingSpan, final @NotNull ReadableSpan otelSpan) {
    final @NotNull SpanData spanData = otelSpan.toSpanData();

    bugtrackingSpan.setData("otel.kind", otelSpan.getKind());

    spanData
        .getAttributes()
        .forEach((attributeKey, value) -> {
          if (value != null) {
            bugtrackingSpan.setData(attributeKey.getKey(), value);
          }
        });

    final @NotNull OtelSpanInfo otelSpanInfo =
        spanDescriptionExtractor.extractSpanInfo(otelSpan.toSpanData(), null, scopes.getOptions());
    bugtrackingSpan.setOperation(otelSpanInfo.getOp());
    bugtrackingSpan.setDescription(otelSpanInfo.getDescription());
  }

  @SuppressWarnings("deprecation")
  private SpanStatus mapOtelStatus(final @NotNull ReadableSpan otelSpan) {
    final @NotNull SpanData otelSpanData = otelSpan.toSpanData();
    final @NotNull StatusData otelStatus = otelSpanData.getStatus();
    final @NotNull StatusCode otelStatusCode = otelStatus.getStatusCode();

    if (StatusCode.OK.equals(otelStatusCode) || StatusCode.UNSET.equals(otelStatusCode)) {
      return SpanStatus.OK;
    }

    final @Nullable Long httpStatus =
        otelSpan.getAttribute(HttpAttributes.HTTP_RESPONSE_STATUS_CODE);
    if (httpStatus != null) {
      final @Nullable SpanStatus spanStatus = SpanStatus.fromHttpStatusCode(httpStatus.intValue());
      if (spanStatus != null) {
        return spanStatus;
      }
    }

    return SpanStatus.UNKNOWN_ERROR;
  }

  private boolean hasBugTrackBeenInitialized() {
    return scopes.isEnabled();
  }

  private @NotNull Map<String, Object> toMapWithStringKeys(final @Nullable Attributes attributes) {
    final @NotNull Map<String, Object> mapWithStringKeys = new HashMap<>();

    if (attributes != null) {
      attributes.forEach((key, value) -> {
        if (key != null) {
          mapWithStringKeys.put(key.getKey(), value);
        }
      });
    }

    return mapWithStringKeys;
  }
}
