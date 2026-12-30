package com.ciplnew.bugtracking.opentelemetry;

import static com.ciplnew.bugtracking.TransactionContext.DEFAULT_TRANSACTION_NAME;
import static com.ciplnew.bugtracking.opentelemetry.InternalSemanticAttributes.IS_REMOTE_PARENT;
import static com.ciplnew.bugtracking.opentelemetry.OtelInternalSpanDetectionUtil.isBugTrackRequest;
import static com.ciplnew.bugtracking.opentelemetry.OtelSpanUtils.getMessagingSystem;
import static com.ciplnew.bugtracking.opentelemetry.OtelSpanUtils.maybeTransferOtelAttribute;

import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.sdk.common.CompletableResultCode;
import io.opentelemetry.sdk.trace.data.SpanData;
import io.opentelemetry.sdk.trace.data.StatusData;
import io.opentelemetry.sdk.trace.export.SpanExporter;
import io.opentelemetry.semconv.HttpAttributes;
import io.opentelemetry.semconv.incubating.MessagingIncubatingAttributes;
import io.opentelemetry.semconv.incubating.ProcessIncubatingAttributes;
import io.opentelemetry.semconv.incubating.ThreadIncubatingAttributes;
import com.ciplnew.bugtracking.Baggage;
import com.ciplnew.bugtracking.DateUtils;
import com.ciplnew.bugtracking.DefaultSpanFactory;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.ISpan;
import com.ciplnew.bugtracking.ITransaction;
import com.ciplnew.bugtracking.Instrumenter;
import com.ciplnew.bugtracking.ScopeType;
import com.ciplnew.bugtracking.ScopesAdapter;
import com.ciplnew.bugtracking.BugTrackDate;
import com.ciplnew.bugtracking.BugTrackInstantDate;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackLongDate;
import com.ciplnew.bugtracking.SpanContext;
import com.ciplnew.bugtracking.SpanId;
import com.ciplnew.bugtracking.SpanOptions;
import com.ciplnew.bugtracking.SpanStatus;
import com.ciplnew.bugtracking.TransactionContext;
import com.ciplnew.bugtracking.TransactionOptions;
import com.ciplnew.bugtracking.featureflags.IFeatureFlagBuffer;
import com.ciplnew.bugtracking.protocol.Contexts;
import com.ciplnew.bugtracking.protocol.FeatureFlag;
import com.ciplnew.bugtracking.protocol.FeatureFlags;
import com.ciplnew.bugtracking.protocol.BugTrackId;
import com.ciplnew.bugtracking.protocol.TransactionNameSource;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class BugTrackSpanExporter implements SpanExporter {
  private volatile boolean stopped = false;
  private final List<SpanData> finishedSpans = new CopyOnWriteArrayList<>();
  private final @NotNull BugTrackWeakSpanStorage spanStorage = BugTrackWeakSpanStorage.getInstance();
  private final @NotNull SpanDescriptionExtractor spanDescriptionExtractor =
      new SpanDescriptionExtractor();
  private final @NotNull OpenTelemetryAttributesExtractor attributesExtractor =
      new OpenTelemetryAttributesExtractor();
  private final @NotNull IScopes scopes;

  private final @NotNull List<String> attributeKeysToRemove =
      Arrays.asList(
          InternalSemanticAttributes.IS_REMOTE_PARENT.getKey(),
          InternalSemanticAttributes.BAGGAGE.getKey(),
          InternalSemanticAttributes.BAGGAGE_MUTABLE.getKey(),
          InternalSemanticAttributes.SAMPLED.getKey(),
          InternalSemanticAttributes.SAMPLE_RATE.getKey(),
          InternalSemanticAttributes.SAMPLE_RAND.getKey(),
          InternalSemanticAttributes.PROFILE_SAMPLED.getKey(),
          InternalSemanticAttributes.PROFILE_SAMPLE_RATE.getKey(),
          InternalSemanticAttributes.PARENT_SAMPLED.getKey(),
          ProcessIncubatingAttributes.PROCESS_COMMAND_ARGS.getKey() // can be very long
          );

  private final @NotNull List<String> attributeToRemoveByPrefix =
      Arrays.asList("http.request.header.", "http.response.header.");
  private static final @NotNull Long SPAN_TIMEOUT = DateUtils.secondsToNanos(5 * 60);

  public static final String TRACE_ORIGIN = "auto.opentelemetry";

  public BugTrackSpanExporter() {
    this(ScopesAdapter.getInstance());
  }

  public BugTrackSpanExporter(final @NotNull IScopes scopes) {
    this.scopes = scopes;
  }

  @Override
  public CompletableResultCode export(Collection<SpanData> spans) {
    if (stopped) {
      // TODO unsure if there's a way to attach a message
      return CompletableResultCode.ofFailure();
    }

    final int openSpanCount = finishedSpans.size();
    final int newSpanCount = spans.size();

    final @NotNull List<SpanData> nonBugTrackRequestSpans = filterOutBugTrackSpans(spans);

    finishedSpans.addAll(nonBugTrackRequestSpans);
    final @NotNull List<SpanData> remaining = maybeSend(finishedSpans);
    final int remainingSpanCount = remaining.size();
    final int sentSpanCount = openSpanCount + newSpanCount - remainingSpanCount;

    scopes
        .getOptions()
        .getLogger()
        .log(
            BugTrackLevel.DEBUG,
            "SpanExporter exported %s spans, %s unset spans remaining.",
            sentSpanCount,
            remainingSpanCount);

    this.finishedSpans.clear();

    final @NotNull BugTrackInstantDate now = new BugTrackInstantDate();

    final @NotNull List<SpanData> nonExpired =
        remaining.stream().filter(span -> !isSpanTooOld(span, now)).collect(Collectors.toList());

    this.finishedSpans.addAll(nonExpired);

    // TODO

    return CompletableResultCode.ofSuccess();
  }

  private boolean isSpanTooOld(final @NotNull SpanData span, final @NotNull BugTrackInstantDate now) {
    final @NotNull BugTrackDate startDate = new BugTrackLongDate(span.getStartEpochNanos());
    boolean isTimedOut = now.diff(startDate) > SPAN_TIMEOUT;
    if (isTimedOut) {
      scopes
          .getOptions()
          .getLogger()
          .log(
              BugTrackLevel.DEBUG,
              "Dropping span %s as it was pending for too long.",
              span.getSpanId());
    }
    return isTimedOut;
  }

  private @NotNull List<SpanData> filterOutBugTrackSpans(final @NotNull Collection<SpanData> spans) {
    return spans.stream()
        .filter(span -> !isBugTrackRequest(scopes, span.getKind(), span.getAttributes()))
        .collect(Collectors.toList());
  }

  private List<SpanData> maybeSend(final @NotNull List<SpanData> spans) {
    final @NotNull List<SpanNode> grouped = groupSpansWithParents(spans);
    final @NotNull List<SpanNode> remaining = new CopyOnWriteArrayList<>(grouped);
    final @NotNull List<SpanNode> rootNodes = findCompletedRootNodes(grouped);

    for (final @NotNull SpanNode rootNode : rootNodes) {
      remaining.remove(rootNode);
      final @Nullable SpanData span = rootNode.getSpan();
      if (span == null) {
        // TODO log
        continue;
      }
      final @Nullable ITransaction transaction = createTransactionForOtelSpan(span);
      if (transaction == null) {
        // TODO log
        continue;
      }

      for (final @NotNull SpanNode childNode : rootNode.getChildren()) {
        createAndFinishSpanForOtelSpan(childNode, transaction, remaining);
      }

      transaction.finish(
          mapOtelStatus(span, transaction), new BugTrackLongDate(span.getEndEpochNanos()));
    }

    return remaining.stream()
        .map(node -> node.getSpan())
        .filter(it -> it != null)
        .collect(Collectors.toList());
  }

  private void createAndFinishSpanForOtelSpan(
      final @NotNull SpanNode spanNode,
      final @NotNull ISpan parentBugTrackSpan,
      final @NotNull List<SpanNode> remaining) {
    remaining.remove(spanNode);
    final @Nullable SpanData spanData = spanNode.getSpan();

    // If this span should be dropped, we still want to create spans for the children of this
    if (spanData == null) {
      for (SpanNode childNode : spanNode.getChildren()) {
        createAndFinishSpanForOtelSpan(childNode, parentBugTrackSpan, remaining);
      }
      return;
    }

    final @NotNull String spanId = spanData.getSpanId();
    final @Nullable IOtelSpanWrapper bugtrackingSpanMaybe =
        spanStorage.getBugTrackSpan(spanData.getSpanContext());
    final @NotNull OtelSpanInfo spanInfo =
        spanDescriptionExtractor.extractSpanInfo(spanData, bugtrackingSpanMaybe, scopes.getOptions());

    scopes
        .getOptions()
        .getLogger()
        .log(
            BugTrackLevel.DEBUG,
            "Creating BugTrack child span for OpenTelemetry span %s (trace %s). Parent span is %s.",
            spanId,
            spanData.getTraceId(),
            spanData.getParentSpanId());
    final @NotNull BugTrackDate startDate = new BugTrackLongDate(spanData.getStartEpochNanos());
    final @NotNull SpanOptions spanOptions = new SpanOptions();
    final @NotNull com.ciplnew.bugtracking.SpanContext spanContext =
        parentBugTrackSpan
            .getSpanContext()
            .copyForChild(
                spanInfo.getOp(),
                parentBugTrackSpan.getSpanContext().getSpanId(),
                new SpanId(spanId));
    spanContext.setDescription(spanInfo.getDescription());
    spanContext.setInstrumenter(Instrumenter.BUGTRACK);
    if (bugtrackingSpanMaybe != null) {
      spanContext.setSamplingDecision(bugtrackingSpanMaybe.getSamplingDecision());
      spanOptions.setOrigin(bugtrackingSpanMaybe.getSpanContext().getOrigin());
    } else {
      spanOptions.setOrigin(TRACE_ORIGIN);
    }

    spanOptions.setStartTimestamp(startDate);

    final @NotNull ISpan bugtrackingChildSpan = parentBugTrackSpan.startChild(spanContext, spanOptions);

    for (Map.Entry<String, Object> dataField :
        toMapWithStringKeys(spanData.getAttributes()).entrySet()) {
      bugtrackingChildSpan.setData(dataField.getKey(), dataField.getValue());
    }

    setOtelInstrumentationInfo(spanData, bugtrackingChildSpan);
    setOtelSpanKind(spanData, bugtrackingChildSpan);
    transferSpanDetails(bugtrackingSpanMaybe, bugtrackingChildSpan);
    transferMessagingSystem(spanData, bugtrackingChildSpan);

    for (SpanNode childNode : spanNode.getChildren()) {
      createAndFinishSpanForOtelSpan(childNode, bugtrackingChildSpan, remaining);
    }

    bugtrackingChildSpan.finish(
        mapOtelStatus(spanData, bugtrackingChildSpan), new BugTrackLongDate(spanData.getEndEpochNanos()));
  }

  private void transferSpanDetails(
      final @Nullable IOtelSpanWrapper sourceSpanMaybe, final @NotNull ISpan targetSpan) {
    if (sourceSpanMaybe != null) {
      final @NotNull IOtelSpanWrapper sourceSpan = sourceSpanMaybe;

      final @NotNull Contexts contexts = sourceSpan.getContexts();
      targetSpan.getContexts().putAll(contexts);

      final @NotNull Map<String, Object> data = sourceSpan.getData();
      for (Map.Entry<String, Object> entry : data.entrySet()) {
        targetSpan.setData(entry.getKey(), entry.getValue());
      }

      final @NotNull SpanContext spanContext = sourceSpan.getSpanContext();
      final @NotNull IFeatureFlagBuffer featureFlagBuffer = spanContext.getFeatureFlagBuffer();
      final @Nullable FeatureFlags featureFlags = featureFlagBuffer.getFeatureFlags();
      if (featureFlags != null) {
        for (FeatureFlag featureFlag : featureFlags.getValues()) {
          targetSpan.setData(
              FeatureFlag.DATA_PREFIX + featureFlag.getFlag(), featureFlag.getResult());
        }
      }

      final @NotNull Map<String, String> tags = sourceSpan.getTags();
      for (Map.Entry<String, String> entry : tags.entrySet()) {
        targetSpan.setTag(entry.getKey(), entry.getValue());
      }

      targetSpan.setStatus(sourceSpan.getStatus());
    }
  }

  private @Nullable ITransaction createTransactionForOtelSpan(final @NotNull SpanData span) {
    final @NotNull String spanId = span.getSpanId();
    final @NotNull String traceId = span.getTraceId();
    final @Nullable IOtelSpanWrapper bugtrackingSpanMaybe =
        spanStorage.getBugTrackSpan(span.getSpanContext());
    final @Nullable IScopes scopesMaybe =
        bugtrackingSpanMaybe != null ? bugtrackingSpanMaybe.getScopes() : null;
    final @NotNull IScopes scopesToUseBeforeForking =
        scopesMaybe == null ? ScopesAdapter.getInstance() : scopesMaybe;
    final @NotNull IScopes scopesToUse =
        scopesToUseBeforeForking.forkedCurrentScope("BugTrackSpanExporter.createTransaction");
    final @NotNull OtelSpanInfo spanInfo =
        spanDescriptionExtractor.extractSpanInfo(span, bugtrackingSpanMaybe, scopesToUse.getOptions());

    scopesToUse
        .getOptions()
        .getLogger()
        .log(
            BugTrackLevel.DEBUG,
            "Creating BugTrack transaction for OpenTelemetry span %s (trace %s).",
            spanId,
            traceId);
    final SpanId bugtrackingSpanId = new SpanId(spanId);

    @Nullable String transactionName = spanInfo.getDescription();
    @NotNull TransactionNameSource transactionNameSource = spanInfo.getTransactionNameSource();
    @Nullable SpanId parentSpanId = null;
    @Nullable Baggage baggage = null;
    @NotNull BugTrackId profilerId = BugTrackId.EMPTY_ID;

    if (bugtrackingSpanMaybe != null) {
      final @NotNull IOtelSpanWrapper bugtrackingSpan = bugtrackingSpanMaybe;
      final @Nullable String transactionNameMaybe = bugtrackingSpan.getTransactionName();
      if (transactionNameMaybe != null) {
        transactionName = transactionNameMaybe;
      }
      final @Nullable TransactionNameSource transactionNameSourceMaybe =
          bugtrackingSpan.getTransactionNameSource();
      if (transactionNameSourceMaybe != null) {
        transactionNameSource = transactionNameSourceMaybe;
      }
      final @NotNull SpanContext spanContext = bugtrackingSpan.getSpanContext();
      parentSpanId = spanContext.getParentSpanId();
      baggage = spanContext.getBaggage();
      profilerId = spanContext.getProfilerId();
    }

    final @NotNull TransactionContext transactionContext =
        new TransactionContext(new BugTrackId(traceId), bugtrackingSpanId, parentSpanId, null, baggage);

    TransactionOptions transactionOptions = new TransactionOptions();

    transactionContext.setName(
        transactionName == null ? DEFAULT_TRANSACTION_NAME : transactionName);
    transactionContext.setTransactionNameSource(transactionNameSource);
    transactionContext.setOperation(spanInfo.getOp());
    transactionContext.setInstrumenter(Instrumenter.BUGTRACK);
    transactionContext.setProfilerId(profilerId);
    if (bugtrackingSpanMaybe != null) {
      transactionContext.setSamplingDecision(bugtrackingSpanMaybe.getSamplingDecision());
      transactionOptions.setOrigin(bugtrackingSpanMaybe.getSpanContext().getOrigin());
    }

    transactionOptions.setStartTimestamp(new BugTrackLongDate(span.getStartEpochNanos()));
    transactionOptions.setSpanFactory(new DefaultSpanFactory());

    ITransaction bugtrackingTransaction =
        scopesToUse.startTransaction(transactionContext, transactionOptions);

    final @NotNull Map<String, Object> otelContext = toOtelContext(span);
    bugtrackingTransaction.setContext("otel", otelContext);

    setOtelInstrumentationInfo(span, bugtrackingTransaction);
    setOtelSpanKind(span, bugtrackingTransaction);
    transferSpanDetails(bugtrackingSpanMaybe, bugtrackingTransaction);

    maybeTransferOtelAttribute(span, bugtrackingTransaction, ThreadIncubatingAttributes.THREAD_ID);
    maybeTransferOtelAttribute(span, bugtrackingTransaction, ThreadIncubatingAttributes.THREAD_NAME);

    transferMessagingSystem(span, bugtrackingTransaction);
    maybeTransferOtelAttribute(
        span, bugtrackingTransaction, MessagingIncubatingAttributes.MESSAGING_DESTINATION_NAME);
    maybeTransferOtelAttribute(
        span, bugtrackingTransaction, MessagingIncubatingAttributes.MESSAGING_OPERATION_TYPE);
    maybeTransferOtelAttribute(
        span, bugtrackingTransaction, MessagingIncubatingAttributes.MESSAGING_MESSAGE_ID);
    maybeTransferOtelAttribute(
        span, bugtrackingTransaction, MessagingIncubatingAttributes.MESSAGING_MESSAGE_BODY_SIZE);
    maybeTransferOtelAttribute(
        span, bugtrackingTransaction, MessagingIncubatingAttributes.MESSAGING_MESSAGE_ENVELOPE_SIZE);

    scopesToUse.configureScope(
        ScopeType.CURRENT,
        scope -> attributesExtractor.extract(span, scope, scopesToUse.getOptions()));

    return bugtrackingTransaction;
  }

  @SuppressWarnings("deprecation")
  private static void transferMessagingSystem(
      final @NotNull SpanData span, final @NotNull ISpan bugtrackingSpan) {
    final @Nullable String messagingSystem = getMessagingSystem(span.getAttributes());
    if (messagingSystem != null) {
      bugtrackingSpan.setData(MessagingIncubatingAttributes.MESSAGING_SYSTEM.getKey(), messagingSystem);
    }
  }

  private List<SpanNode> findCompletedRootNodes(final @NotNull List<SpanNode> grouped) {
    final @NotNull Predicate<SpanNode> isRootPredicate =
        node -> {
          return node.getParentNode() == null && node.getSpan() != null;
        };
    return grouped.stream().filter(isRootPredicate).collect(Collectors.toList());
  }

  private List<SpanNode> groupSpansWithParents(final @NotNull List<SpanData> spans) {
    final @NotNull Map<String, SpanNode> nodeMap = new HashMap<>();

    for (final @NotNull SpanData spanData : spans) {
      createOrUpdateSpanNodeAndRefs(nodeMap, spanData);
    }

    return nodeMap.values().stream().collect(Collectors.toList());
  }

  private void createOrUpdateSpanNodeAndRefs(
      final @NotNull Map<String, SpanNode> nodeMap, final @NotNull SpanData spanData) {
    final @NotNull String spanId = spanData.getSpanId();
    final String parentId = getParentId(spanData);
    if (parentId == null) {
      createOrUpdateNode(nodeMap, spanId, spanData, null, null);
      return;
    }

    final @NotNull SpanNode parentNode = createOrGetParentNode(nodeMap, parentId);
    final @NotNull SpanNode spanNode =
        createOrUpdateNode(nodeMap, spanId, spanData, null, parentNode);
    parentNode.addChild(spanNode);
  }

  private @Nullable String getParentId(final @NotNull SpanData spanData) {
    final @NotNull String parentSpanId = spanData.getParentSpanId();
    final @Nullable Boolean isRemoteParent = spanData.getAttributes().get(IS_REMOTE_PARENT);
    if (isRemoteParent != null && isRemoteParent) {
      return null;
    }
    if (io.opentelemetry.api.trace.SpanId.isValid(parentSpanId)) {
      return parentSpanId;
    }
    return null;
  }

  private @NotNull SpanNode createOrGetParentNode(
      final @NotNull Map<String, SpanNode> nodeMap, final @NotNull String spanId) {
    final @Nullable SpanNode existingNode = nodeMap.get(spanId);

    if (existingNode == null) {
      return createOrUpdateNode(nodeMap, spanId, null, null, null);
    }

    return existingNode;
  }

  // TODO do we ever pass children?
  private @NotNull SpanNode createOrUpdateNode(
      final @NotNull Map<String, SpanNode> nodeMap,
      final @NotNull String spanId,
      final @Nullable SpanData spanData,
      final @Nullable List<SpanNode> children,
      final @Nullable SpanNode parentNode) {
    final @Nullable SpanNode existingNode = nodeMap.get(spanId);

    if (existingNode != null) {
      final @Nullable SpanData existingNodeSpan = existingNode.getSpan();

      if (existingNodeSpan != null) {
        // If span is already set, nothing to do here
        return existingNode;
      }

      // If span is not set yet, we update it
      existingNode.setSpan(spanData);
      existingNode.setParentNode(parentNode);

      return existingNode;
    }

    final @NotNull SpanNode spanNode = new SpanNode(spanId);
    spanNode.setSpan(spanData);
    spanNode.setParentNode(parentNode);
    spanNode.addChildren(children);

    nodeMap.put(spanId, spanNode);

    return spanNode;
  }

  @SuppressWarnings("deprecation")
  private SpanStatus mapOtelStatus(
      final @NotNull SpanData otelSpanData, final @NotNull ISpan bugtrackingSpan) {
    final @Nullable SpanStatus existingStatus = bugtrackingSpan.getStatus();
    if (existingStatus != null && existingStatus != SpanStatus.UNKNOWN_ERROR) {
      return existingStatus;
    }

    final @NotNull StatusData otelStatus = otelSpanData.getStatus();
    final @NotNull StatusCode otelStatusCode = otelStatus.getStatusCode();

    if (StatusCode.OK.equals(otelStatusCode) || StatusCode.UNSET.equals(otelStatusCode)) {
      return SpanStatus.OK;
    }

    final @Nullable Long httpStatus =
        otelSpanData.getAttributes().get(HttpAttributes.HTTP_RESPONSE_STATUS_CODE);
    if (httpStatus != null) {
      final @Nullable SpanStatus spanStatus = SpanStatus.fromHttpStatusCode(httpStatus.intValue());
      if (spanStatus != null) {
        return spanStatus;
      }
    }

    return SpanStatus.UNKNOWN_ERROR;
  }

  private @NotNull Map<String, Object> toOtelContext(final @NotNull SpanData spanData) {
    final @NotNull Map<String, Object> context = new HashMap<>();

    context.put("attributes", toMapWithStringKeys(spanData.getAttributes()));
    context.put("resource", toMapWithStringKeys(spanData.getResource().getAttributes()));

    return context;
  }

  private @NotNull Map<String, Object> toMapWithStringKeys(final @Nullable Attributes attributes) {
    final @NotNull Map<String, Object> mapWithStringKeys = new HashMap<>();

    if (attributes != null) {
      attributes.forEach((key, value) -> {
        if (key != null) {
          final @NotNull String stringKey = key.getKey();
          if (!shouldRemoveAttribute(stringKey)) {
            mapWithStringKeys.put(stringKey, value);
          }
        }
      });
    }

    return mapWithStringKeys;
  }

  private boolean shouldRemoveAttribute(final @NotNull String key) {
    if (attributeKeysToRemove.contains(key)) {
      return true;
    }

    for (String prefix : attributeToRemoveByPrefix) {
      if (key.startsWith(prefix)) {
        return true;
      }
    }

    return false;
  }

  private void setOtelInstrumentationInfo(
      final @NotNull SpanData span, final @NotNull ISpan bugtrackingTransaction) {
    final @Nullable String otelInstrumentationName = span.getInstrumentationScopeInfo().getName();
    if (otelInstrumentationName != null) {
      bugtrackingTransaction.setData("otel.instrumentation.name", otelInstrumentationName);
    }

    final @Nullable String otelInstrumentationVersion =
        span.getInstrumentationScopeInfo().getVersion();
    if (otelInstrumentationVersion != null) {
      bugtrackingTransaction.setData("otel.instrumentation.version", otelInstrumentationVersion);
    }
  }

  private void setOtelSpanKind(final @NotNull SpanData otelSpan, final @NotNull ISpan bugtrackingSpan) {
    bugtrackingSpan.setData("otel.kind", otelSpan.getKind().name());
  }

  @Override
  public CompletableResultCode flush() {
    scopes.flush(10000);
    return CompletableResultCode.ofSuccess();
  }

  @Override
  public CompletableResultCode shutdown() {
    stopped = true;
    scopes.close();
    return CompletableResultCode.ofSuccess();
  }
}
