package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.clientreport.DiscardReason;
import com.ciplnew.bugtracking.exception.BugTrackEnvelopeException;
import com.ciplnew.bugtracking.hints.AbnormalExit;
import com.ciplnew.bugtracking.hints.ApplyScopeData;
import com.ciplnew.bugtracking.hints.Backfillable;
import com.ciplnew.bugtracking.hints.Cached;
import com.ciplnew.bugtracking.hints.DiskFlushNotification;
import com.ciplnew.bugtracking.hints.TransactionEnd;
import com.ciplnew.bugtracking.internal.eventprocessor.BugTrackEventProcessor;
import com.ciplnew.bugtracking.internal.hints.NonErrored;
import com.ciplnew.bugtracking.logger.ILoggerBatchProcessor;
import com.ciplnew.bugtracking.metrics.IMetricsBatchProcessor;
import com.ciplnew.bugtracking.protocol.Contexts;
import com.ciplnew.bugtracking.protocol.DebugMeta;
import com.ciplnew.bugtracking.protocol.FeatureFlags;
import com.ciplnew.bugtracking.protocol.Feedback;
import com.ciplnew.bugtracking.protocol.BugTrackId;
import com.ciplnew.bugtracking.protocol.BugTrackTransaction;
import com.ciplnew.bugtracking.transport.ITransport;
import com.ciplnew.bugtracking.transport.RateLimiter;
import com.ciplnew.bugtracking.util.*;
import java.io.Closeable;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.TestOnly;

public final class BugTrackClient implements IBugTrackClient {
  static final String BUGTRACK_PROTOCOL_VERSION = "7";

  private boolean enabled;

  private final @NotNull BugTrackOptions options;
  private final @NotNull ITransport transport;
  private final @NotNull ILoggerBatchProcessor loggerBatchProcessor;
  private final @NotNull IMetricsBatchProcessor metricsBatchProcessor;

  @Override
  public boolean isEnabled() {
    return enabled;
  }

  public BugTrackClient(final @NotNull BugTrackOptions options) {
    this.options = Objects.requireNonNull(options, "BugTrackOptions is required.");
    this.enabled = true;

    ITransportFactory transportFactory = options.getTransportFactory();
    if (transportFactory instanceof NoOpTransportFactory) {
      transportFactory = new AsyncHttpTransportFactory();
      options.setTransportFactory(transportFactory);
    }

    final RequestDetailsResolver requestDetailsResolver = new RequestDetailsResolver(options);
    transport = transportFactory.create(options, requestDetailsResolver.resolve());
    loggerBatchProcessor = options.getLogs().getLoggerBatchProcessorFactory().create(options, this);
    metricsBatchProcessor =
        options.getMetrics().getMetricsBatchProcessorFactory().create(options, this);
  }

  private boolean shouldApplyScopeData(
      final @NotNull BugTrackBaseEvent event, final @NotNull Hint hint) {
    if (HintUtils.shouldApplyScopeData(hint)) {
      return true;
    } else {
      options
          .getLogger()
          .log(BugTrackLevel.DEBUG, "Event was cached so not applying scope: %s", event.getEventId());
      return false;
    }
  }

  private boolean shouldApplyScopeData(final @NotNull CheckIn event, final @NotNull Hint hint) {
    if (HintUtils.shouldApplyScopeData(hint)) {
      return true;
    } else {
      options
          .getLogger()
          .log(
              BugTrackLevel.DEBUG,
              "Check-in was cached so not applying scope: %s",
              event.getCheckInId());
      return false;
    }
  }

  @Override
  public @NotNull BugTrackId captureEvent(
      @NotNull BugTrackEvent event, final @Nullable IScope scope, @Nullable Hint hint) {
    Objects.requireNonNull(event, "BugTrackEvent is required.");

    // Drop silently to prevent recursion; a log here can re-enter through a logging integration.
    if (BugTrackCallbackReentrancyGuard.isActive()) {
      return BugTrackId.EMPTY_ID;
    }

    if (hint == null) {
      hint = new Hint();
    }

    // Cached envelopes (e.g. native crashes from the outbox) already carry their attachments as
    // envelope items. Re-applying scope attachments here would duplicate them.
    if (shouldApplyScopeData(event, hint) && !HintUtils.hasType(hint, Cached.class)) {
      addScopeAttachmentsToHint(scope, hint);
    }

    options.getLogger().log(BugTrackLevel.DEBUG, "Capturing event: %s", event.getEventId());

    if (event != null) {
      final Throwable eventThrowable = event.getThrowable();
      if (eventThrowable != null
          && ExceptionUtils.isIgnored(options.getIgnoredExceptionsForType(), eventThrowable)) {
        options
            .getLogger()
            .log(
                BugTrackLevel.DEBUG,
                "Event was dropped as the exception %s is ignored",
                eventThrowable.getClass());
        options
            .getClientReportRecorder()
            .recordLostEvent(DiscardReason.EVENT_PROCESSOR, DataCategory.Error);
        return BugTrackId.EMPTY_ID;
      }

      if (ErrorUtils.isIgnored(options.getIgnoredErrors(), event)) {
        options
            .getLogger()
            .log(
                BugTrackLevel.DEBUG,
                "Event was dropped as it matched a string/pattern in ignoredErrors",
                event.getMessage());
        options
            .getClientReportRecorder()
            .recordLostEvent(DiscardReason.EVENT_PROCESSOR, DataCategory.Error);
        return BugTrackId.EMPTY_ID;
      }
    }

    if (shouldApplyScopeData(event, hint)) {
      // Event has already passed through here before it was cached
      // Going through again could be reading data that is no longer relevant
      // i.e proguard id, app version, threads
      event = applyScope(event, scope, hint);

      if (event == null) {
        options.getLogger().log(BugTrackLevel.DEBUG, "Event was dropped by applyScope");
        return BugTrackId.EMPTY_ID;
      }
    }

    event = processEvent(event, hint, options.getEventProcessors());

    if (event != null) {
      event = executeBeforeSend(event, hint);

      if (event == null) {
        options.getLogger().log(BugTrackLevel.DEBUG, "Event was dropped by beforeSend");
      }
    }

    if (event != null) {
      event = EventSizeLimitingUtils.limitEventSize(event, hint, options);
    }

    if (event == null) {
      return BugTrackId.EMPTY_ID;
    }

    @Nullable
    Session sessionBeforeUpdate =
        scope != null ? scope.withSession((@Nullable Session session) -> {}) : null;
    @Nullable Session session = null;

    if (event != null) {
      // https://develop.bugtrack.dev/sdk/sessions/#terminal-session-states
      if (sessionBeforeUpdate == null || !sessionBeforeUpdate.isTerminated()) {
        session = updateSessionData(event, hint, scope);
      }

      if (!sample()) {
        options
            .getLogger()
            .log(
                BugTrackLevel.DEBUG,
                "Event %s was dropped due to sampling decision.",
                event.getEventId());
        options
            .getClientReportRecorder()
            .recordLostEvent(DiscardReason.SAMPLE_RATE, DataCategory.Error);
        // setting event as null to not be sent as its been discarded by sample rate
        event = null;
      }
    }

    final boolean shouldSendSessionUpdate =
        shouldSendSessionUpdateForDroppedEvent(sessionBeforeUpdate, session);

    if (event == null && !shouldSendSessionUpdate) {
      options
          .getLogger()
          .log(
              BugTrackLevel.DEBUG,
              "Not sending session update for dropped event as it did not cause the session health to change.");
      return BugTrackId.EMPTY_ID;
    }

    BugTrackId bugtrackId = BugTrackId.EMPTY_ID;
    if (event != null && event.getEventId() != null) {
      bugtrackId = event.getEventId();
    }

    final boolean isBackfillable = HintUtils.hasType(hint, Backfillable.class);
    final boolean isCached =
        HintUtils.hasType(hint, Cached.class) && !HintUtils.hasType(hint, ApplyScopeData.class);
    // if event is backfillable or cached we don't wanna trigger capture replay, because it's
    // an event from the past. If it's cached, but with ApplyScopeData, it comes from the outbox
    // folder and we still want to capture replay (e.g. a native captureException error)
    if (event != null
        && !isBackfillable
        && !isCached
        && (isErrored(event, hint) || event.isCrashed())) {
      boolean shouldCaptureReplay = true;
      final BugTrackReplayOptions.BeforeErrorSamplingCallback beforeErrorSampling =
          options.getSessionReplay().getBeforeErrorSampling();
      if (beforeErrorSampling != null) {
        try (final @NotNull IBugTrackLifecycleToken ignored = BugTrackCallbackReentrancyGuard.enter()) {
          shouldCaptureReplay = beforeErrorSampling.execute(event, hint);
        } catch (Throwable e) {
          options
              .getLogger()
              .log(
                  BugTrackLevel.ERROR,
                  "The beforeErrorSampling callback threw an exception. Skipping replay capture.",
                  e);
          if (!BugTrackId.EMPTY_ID.equals(options.getReplayController().getReplayId())) {
            options
                .getClientReportRecorder()
                .recordLostEvent(DiscardReason.CALLBACK_ERROR, DataCategory.Replay);
          }
          shouldCaptureReplay = false;
        }
      }
      if (shouldCaptureReplay) {
        final @NotNull BugTrackId scopeReplayId =
            scope != null ? scope.getReplayId() : BugTrackId.EMPTY_ID;
        final @NotNull BugTrackId capturedReplayId =
            options.getReplayController().captureReplay(event.isCrashed());
        final @NotNull BugTrackId replayId =
            !capturedReplayId.equals(BugTrackId.EMPTY_ID) ? capturedReplayId : scopeReplayId;
        if (scope != null && !replayId.equals(BugTrackId.EMPTY_ID)) {
          final @Nullable ITransaction transaction = scope.getTransaction();
          if (transaction != null) {
            final @Nullable Baggage baggage = transaction.getSpanContext().getBaggage();
            if (baggage != null) {
              baggage.forceSetReplayId(replayId);
            }
          }
        }
      }
    }

    try {
      final @Nullable TraceContext traceContext = getTraceContext(scope, hint, event);
      final boolean shouldSendAttachments = event != null;
      List<Attachment> attachments = shouldSendAttachments ? getAttachments(hint) : null;
      final @Nullable BugTrackEnvelope envelope =
          buildEnvelope(
              event,
              attachments,
              session,
              traceContext,
              null,
              shouldSendAttachments ? hint.getEnvelopeItems() : null);

      hint.clear();
      if (envelope != null) {
        bugtrackId = sendEnvelope(envelope, hint);
      }
    } catch (IOException | BugTrackEnvelopeException e) {
      options.getLogger().log(BugTrackLevel.WARNING, e, "Capturing event %s failed.", bugtrackId);

      // if there was an error capturing the event, we return an emptyId
      HintUtils.setCaptureFailed(hint);
      bugtrackId = BugTrackId.EMPTY_ID;
    }

    // if we encountered a crash/abnormal exit finish tracing in order to persist and send
    // any running transaction / profiling data.
    if (scope != null) {
      finalizeTransaction(scope, hint);
    }

    return bugtrackId;
  }

  private void finalizeTransaction(final @NotNull IScope scope, final @NotNull Hint hint) {
    final @Nullable ITransaction transaction = scope.getTransaction();
    if (transaction != null) {
      if (HintUtils.hasType(hint, TransactionEnd.class)) {
        final Object bugtrackSdkHint = HintUtils.getBugTrackSdkHint(hint);
        if (bugtrackSdkHint instanceof DiskFlushNotification) {
          ((DiskFlushNotification) bugtrackSdkHint).setFlushable(transaction.getEventId());
          transaction.forceFinish(SpanStatus.ABORTED, false, hint);
        } else {
          transaction.forceFinish(SpanStatus.ABORTED, false, null);
        }
      }
    }
  }

  @Override
  public @NotNull BugTrackId captureReplayEvent(
      @NotNull BugTrackReplayEvent event, final @Nullable IScope scope, @Nullable Hint hint) {
    Objects.requireNonNull(event, "SessionReplay is required.");

    // Drop silently to prevent recursion; a log here can re-enter through a logging integration.
    if (BugTrackCallbackReentrancyGuard.isActive()) {
      return BugTrackId.EMPTY_ID;
    }

    if (hint == null) {
      hint = new Hint();
    }

    if (shouldApplyScopeData(event, hint)) {
      applyScope(event, scope);
    }

    options.getLogger().log(BugTrackLevel.DEBUG, "Capturing session replay: %s", event.getEventId());

    BugTrackId bugtrackId = BugTrackId.EMPTY_ID;
    if (event.getEventId() != null) {
      bugtrackId = event.getEventId();
    }

    event = processReplayEvent(event, hint, options.getEventProcessors());

    if (event != null) {
      event = executeBeforeSendReplay(event, hint);

      if (event == null) {
        options.getLogger().log(BugTrackLevel.DEBUG, "Event was dropped by beforeSendReplay");
      }
    }

    if (event == null) {
      return BugTrackId.EMPTY_ID;
    }

    try {
      final @Nullable TraceContext traceContext = getTraceContext(scope, hint, event, null);
      final boolean cleanupReplayFolder = HintUtils.hasType(hint, Backfillable.class);
      final BugTrackEnvelope envelope =
          buildEnvelope(event, hint.getReplayRecording(), traceContext, cleanupReplayFolder);

      hint.clear();
      transport.send(envelope, hint);
    } catch (IOException e) {
      options.getLogger().log(BugTrackLevel.WARNING, e, "Capturing event %s failed.", bugtrackId);

      // if there was an error capturing the event, we return an emptyId
      bugtrackId = BugTrackId.EMPTY_ID;
    }

    return bugtrackId;
  }

  private void addScopeAttachmentsToHint(@Nullable IScope scope, @NotNull Hint hint) {
    if (scope != null) {
      hint.addAttachments(scope.getAttachments());
    }
  }

  private boolean shouldSendSessionUpdateForDroppedEvent(
      @Nullable Session sessionBeforeUpdate, @Nullable Session sessionAfterUpdate) {
    if (sessionAfterUpdate == null) {
      return false;
    }

    if (sessionBeforeUpdate == null) {
      return true;
    }

    final boolean didSessionMoveToCrashedState =
        sessionAfterUpdate.getStatus() == Session.State.Crashed
            && sessionBeforeUpdate.getStatus() != Session.State.Crashed;
    if (didSessionMoveToCrashedState) {
      return true;
    }

    final boolean didSessionMoveToErroredState =
        sessionAfterUpdate.errorCount() > 0 && sessionBeforeUpdate.errorCount() <= 0;
    if (didSessionMoveToErroredState) {
      return true;
    }

    return false;
  }

  private @Nullable List<Attachment> getAttachments(final @NotNull Hint hint) {
    @NotNull final List<Attachment> attachments = hint.getAttachments();

    @Nullable final Attachment screenshot = hint.getScreenshot();
    if (screenshot != null) {
      attachments.add(screenshot);
    }

    @Nullable final Attachment viewHierarchy = hint.getViewHierarchy();
    if (viewHierarchy != null) {
      attachments.add(viewHierarchy);
    }

    @Nullable final Attachment threadDump = hint.getThreadDump();
    if (threadDump != null) {
      attachments.add(threadDump);
    }

    @Nullable final Attachment tombstone = hint.getTombstone();
    if (tombstone != null) {
      attachments.add(tombstone);
    }

    return attachments;
  }

  private @Nullable BugTrackEnvelope buildEnvelope(
      final @Nullable BugTrackBaseEvent event,
      final @Nullable List<Attachment> attachments,
      final @Nullable Session session,
      final @Nullable TraceContext traceContext,
      final @Nullable ProfilingTraceData profilingTraceData,
      final @Nullable List<BugTrackEnvelopeItem> extraItems)
      throws IOException, BugTrackEnvelopeException {
    BugTrackId bugtrackId = null;

    final List<BugTrackEnvelopeItem> envelopeItems = new ArrayList<>();

    if (event != null) {
      final BugTrackEnvelopeItem eventItem =
          BugTrackEnvelopeItem.fromEvent(options.getSerializer(), event);
      envelopeItems.add(eventItem);
      bugtrackId = event.getEventId();
    }

    if (session != null) {
      final BugTrackEnvelopeItem sessionItem =
          BugTrackEnvelopeItem.fromSession(options.getSerializer(), session);
      envelopeItems.add(sessionItem);
    }

    if (profilingTraceData != null) {
      final BugTrackEnvelopeItem profilingTraceItem =
          BugTrackEnvelopeItem.fromProfilingTrace(
              profilingTraceData, options.getMaxTraceFileSize(), options.getSerializer());
      envelopeItems.add(profilingTraceItem);

      if (bugtrackId == null) {
        bugtrackId = new BugTrackId(profilingTraceData.getProfileId());
      }
    }

    if (attachments != null) {
      for (final Attachment attachment : attachments) {
        final BugTrackEnvelopeItem attachmentItem =
            BugTrackEnvelopeItem.fromAttachment(
                options.getSerializer(),
                options.getLogger(),
                attachment,
                options.getMaxAttachmentSize());
        envelopeItems.add(attachmentItem);
      }
    }

    if (extraItems != null) {
      envelopeItems.addAll(extraItems);
    }

    if (!envelopeItems.isEmpty()) {
      final BugTrackEnvelopeHeader envelopeHeader =
          new BugTrackEnvelopeHeader(bugtrackId, options.getSdkVersion(), traceContext);

      return new BugTrackEnvelope(envelopeHeader, envelopeItems);
    }

    return null;
  }

  @Nullable
  private BugTrackEvent processEvent(
      @NotNull BugTrackEvent event,
      final @NotNull Hint hint,
      final @NotNull List<EventProcessor> eventProcessors) {
    for (final EventProcessor processor : eventProcessors) {
      try {
        // only wire backfillable events through the backfilling processors, skip from others, and
        // the other way around
        final boolean isBackfillingProcessor = processor instanceof BackfillingEventProcessor;
        final boolean isBackfillable = HintUtils.hasType(hint, Backfillable.class);
        if (isBackfillable && isBackfillingProcessor) {
          event = processor.process(event, hint);
        } else if (!isBackfillable && !isBackfillingProcessor) {
          event = processor.process(event, hint);
        }
      } catch (Throwable e) {
        options
            .getLogger()
            .log(
                BugTrackLevel.ERROR,
                e,
                "An exception occurred while processing event by processor: %s",
                processor.getClass().getName());
        if (!(processor instanceof BugTrackEventProcessor)) {
          options
              .getClientReportRecorder()
              .recordLostEvent(DiscardReason.CALLBACK_ERROR, DataCategory.Error);
          return null;
        }
      }

      if (event == null) {
        options
            .getLogger()
            .log(
                BugTrackLevel.DEBUG,
                "Event was dropped by a processor: %s",
                processor.getClass().getName());
        options
            .getClientReportRecorder()
            .recordLostEvent(DiscardReason.EVENT_PROCESSOR, DataCategory.Error);
        break;
      }
    }
    return event;
  }

  private void recordLostLogEvent(
      final @NotNull DiscardReason reason, final @NotNull BugTrackLogEvent event) {
    options.getClientReportRecorder().recordLostEvent(reason, DataCategory.LogItem);
    final long numberOfBytes =
        JsonSerializationUtils.byteSizeOf(options.getSerializer(), options.getLogger(), event);
    options.getClientReportRecorder().recordLostEvent(reason, DataCategory.LogByte, numberOfBytes);
  }

  private void recordLostMetricsEvent(
      final @NotNull DiscardReason reason, final @NotNull BugTrackMetricsEvent event) {
    options.getClientReportRecorder().recordLostEvent(reason, DataCategory.TraceMetric);
    final long numberOfBytes =
        JsonSerializationUtils.byteSizeOf(options.getSerializer(), options.getLogger(), event);
    options
        .getClientReportRecorder()
        .recordLostEvent(reason, DataCategory.TraceMetricByte, numberOfBytes);
  }

  @Nullable
  private BugTrackLogEvent processLogEvent(
      @NotNull BugTrackLogEvent event, final @NotNull List<EventProcessor> eventProcessors) {
    for (final EventProcessor processor : eventProcessors) {
      final @NotNull BugTrackLogEvent eventBeforeProcessor = event;
      try {
        event = processor.process(event);
      } catch (Throwable e) {
        options
            .getLogger()
            .log(
                BugTrackLevel.ERROR,
                e,
                "An exception occurred while processing log event by processor: %s",
                processor.getClass().getName());
        if (!(processor instanceof BugTrackEventProcessor)) {
          recordLostLogEvent(DiscardReason.CALLBACK_ERROR, eventBeforeProcessor);
          return null;
        }
      }

      if (event == null) {
        options
            .getLogger()
            .log(
                BugTrackLevel.DEBUG,
                "Log event was dropped by a processor: %s",
                processor.getClass().getName());
        recordLostLogEvent(DiscardReason.EVENT_PROCESSOR, eventBeforeProcessor);
        break;
      }
    }
    return event;
  }

  @Nullable
  private BugTrackMetricsEvent processMetricsEvent(
      @NotNull BugTrackMetricsEvent event,
      final @NotNull List<EventProcessor> eventProcessors,
      final @NotNull Hint hint) {
    for (final EventProcessor processor : eventProcessors) {
      final @NotNull BugTrackMetricsEvent eventBeforeProcessor = event;
      try {
        event = processor.process(event, hint);
      } catch (Throwable e) {
        options
            .getLogger()
            .log(
                BugTrackLevel.ERROR,
                e,
                "An exception occurred while processing metrics event by processor: %s",
                processor.getClass().getName());
        if (!(processor instanceof BugTrackEventProcessor)) {
          recordLostMetricsEvent(DiscardReason.CALLBACK_ERROR, eventBeforeProcessor);
          return null;
        }
      }

      if (event == null) {
        options
            .getLogger()
            .log(
                BugTrackLevel.DEBUG,
                "Metrics event was dropped by a processor: %s",
                processor.getClass().getName());
        recordLostMetricsEvent(DiscardReason.EVENT_PROCESSOR, eventBeforeProcessor);
        break;
      }
    }
    return event;
  }

  private @Nullable BugTrackTransaction processTransaction(
      @NotNull BugTrackTransaction transaction,
      final @NotNull Hint hint,
      final @NotNull List<EventProcessor> eventProcessors,
      final boolean hasProfile) {
    for (final EventProcessor processor : eventProcessors) {
      final int spanCountBeforeProcessor = transaction.getSpans().size();
      try {
        transaction = processor.process(transaction, hint);
      } catch (Throwable e) {
        options
            .getLogger()
            .log(
                BugTrackLevel.ERROR,
                e,
                "An exception occurred while processing transaction by processor: %s",
                processor.getClass().getName());
        if (!(processor instanceof BugTrackEventProcessor)) {
          options
              .getClientReportRecorder()
              .recordLostEvent(DiscardReason.CALLBACK_ERROR, DataCategory.Transaction);
          options
              .getClientReportRecorder()
              .recordLostEvent(
                  DiscardReason.CALLBACK_ERROR, DataCategory.Span, spanCountBeforeProcessor + 1);
          if (hasProfile) {
            options
                .getClientReportRecorder()
                .recordLostEvent(DiscardReason.CALLBACK_ERROR, DataCategory.Profile);
          }
          return null;
        }
      }
      final int spanCountAfterProcessor = transaction == null ? 0 : transaction.getSpans().size();

      if (transaction == null) {
        options
            .getLogger()
            .log(
                BugTrackLevel.DEBUG,
                "Transaction was dropped by a processor: %s",
                processor.getClass().getName());
        options
            .getClientReportRecorder()
            .recordLostEvent(DiscardReason.EVENT_PROCESSOR, DataCategory.Transaction);
        // If we drop a transaction, we are also dropping all its spans (+1 for the root span)
        options
            .getClientReportRecorder()
            .recordLostEvent(
                DiscardReason.EVENT_PROCESSOR, DataCategory.Span, spanCountBeforeProcessor + 1);
        if (hasProfile) {
          options
              .getClientReportRecorder()
              .recordLostEvent(DiscardReason.EVENT_PROCESSOR, DataCategory.Profile);
        }
        break;
      } else if (spanCountAfterProcessor < spanCountBeforeProcessor) {
        // If the callback removed some spans, we report it
        final int droppedSpanCount = spanCountBeforeProcessor - spanCountAfterProcessor;
        options
            .getLogger()
            .log(
                BugTrackLevel.DEBUG,
                "%d spans were dropped by a processor: %s",
                droppedSpanCount,
                processor.getClass().getName());
        options
            .getClientReportRecorder()
            .recordLostEvent(DiscardReason.EVENT_PROCESSOR, DataCategory.Span, droppedSpanCount);
      }
    }
    return transaction;
  }

  @Nullable
  private BugTrackReplayEvent processReplayEvent(
      @NotNull BugTrackReplayEvent replayEvent,
      final @NotNull Hint hint,
      final @NotNull List<EventProcessor> eventProcessors) {
    for (final EventProcessor processor : eventProcessors) {
      try {
        replayEvent = processor.process(replayEvent, hint);
      } catch (Throwable e) {
        options
            .getLogger()
            .log(
                BugTrackLevel.ERROR,
                e,
                "An exception occurred while processing replay event by processor: %s",
                processor.getClass().getName());
        if (!(processor instanceof BugTrackEventProcessor)) {
          options
              .getClientReportRecorder()
              .recordLostEvent(DiscardReason.CALLBACK_ERROR, DataCategory.Replay);
          return null;
        }
      }

      if (replayEvent == null) {
        options
            .getLogger()
            .log(
                BugTrackLevel.DEBUG,
                "Replay event was dropped by a processor: %s",
                processor.getClass().getName());
        options
            .getClientReportRecorder()
            .recordLostEvent(DiscardReason.EVENT_PROCESSOR, DataCategory.Replay);
        break;
      }
    }
    return replayEvent;
  }

  @Nullable
  private BugTrackEvent processFeedbackEvent(
      @NotNull BugTrackEvent feedbackEvent,
      final @NotNull Hint hint,
      final @NotNull List<EventProcessor> eventProcessors) {
    for (final EventProcessor processor : eventProcessors) {
      try {
        feedbackEvent = processor.process(feedbackEvent, hint);
      } catch (Throwable e) {
        options
            .getLogger()
            .log(
                BugTrackLevel.ERROR,
                e,
                "An exception occurred while processing feedback event by processor: %s",
                processor.getClass().getName());
        if (!(processor instanceof BugTrackEventProcessor)) {
          options
              .getClientReportRecorder()
              .recordLostEvent(DiscardReason.CALLBACK_ERROR, DataCategory.Feedback);
          return null;
        }
      }

      if (feedbackEvent == null) {
        options
            .getLogger()
            .log(
                BugTrackLevel.DEBUG,
                "Feedback event was dropped by a processor: %s",
                processor.getClass().getName());
        options
            .getClientReportRecorder()
            .recordLostEvent(DiscardReason.EVENT_PROCESSOR, DataCategory.Feedback);
        break;
      }
    }
    return feedbackEvent;
  }

  @Deprecated
  @Override
  public void captureUserFeedback(final @NotNull UserFeedback userFeedback) {
    Objects.requireNonNull(userFeedback, "BugTrackEvent is required.");

    if (BugTrackId.EMPTY_ID.equals(userFeedback.getEventId())) {
      options.getLogger().log(BugTrackLevel.WARNING, "Capturing userFeedback without a BugTrack Id.");
      return;
    }
    options
        .getLogger()
        .log(BugTrackLevel.DEBUG, "Capturing userFeedback: %s", userFeedback.getEventId());

    try {
      final @NotNull BugTrackEnvelope envelope = buildEnvelope(userFeedback);
      sendEnvelope(envelope, null);
    } catch (IOException e) {
      options
          .getLogger()
          .log(
              BugTrackLevel.WARNING,
              e,
              "Capturing user feedback %s failed.",
              userFeedback.getEventId());
    }
  }

  @Deprecated
  private @NotNull BugTrackEnvelope buildEnvelope(final @NotNull UserFeedback userFeedback) {
    final List<BugTrackEnvelopeItem> envelopeItems = new ArrayList<>();

    final BugTrackEnvelopeItem userFeedbackItem =
        BugTrackEnvelopeItem.fromUserFeedback(options.getSerializer(), userFeedback);
    envelopeItems.add(userFeedbackItem);

    final BugTrackEnvelopeHeader envelopeHeader =
        new BugTrackEnvelopeHeader(userFeedback.getEventId(), options.getSdkVersion());

    return new BugTrackEnvelope(envelopeHeader, envelopeItems);
  }

  private @NotNull BugTrackEnvelope buildEnvelope(
      final @NotNull CheckIn checkIn, final @Nullable TraceContext traceContext) {
    final List<BugTrackEnvelopeItem> envelopeItems = new ArrayList<>();

    final BugTrackEnvelopeItem checkInItem =
        BugTrackEnvelopeItem.fromCheckIn(options.getSerializer(), checkIn);
    envelopeItems.add(checkInItem);

    final BugTrackEnvelopeHeader envelopeHeader =
        new BugTrackEnvelopeHeader(checkIn.getCheckInId(), options.getSdkVersion(), traceContext);

    return new BugTrackEnvelope(envelopeHeader, envelopeItems);
  }

  private @NotNull BugTrackEnvelope buildEnvelope(final @NotNull BugTrackLogEvents logEvents) {
    final List<BugTrackEnvelopeItem> envelopeItems = new ArrayList<>();

    final BugTrackEnvelopeItem logItem =
        BugTrackEnvelopeItem.fromLogs(options.getSerializer(), logEvents);
    envelopeItems.add(logItem);

    final BugTrackEnvelopeHeader envelopeHeader =
        new BugTrackEnvelopeHeader(null, options.getSdkVersion(), null);

    return new BugTrackEnvelope(envelopeHeader, envelopeItems);
  }

  private @NotNull BugTrackEnvelope buildEnvelope(final @NotNull BugTrackMetricsEvents metricsEvents) {
    final List<BugTrackEnvelopeItem> envelopeItems = new ArrayList<>();

    final BugTrackEnvelopeItem metricsItem =
        BugTrackEnvelopeItem.fromMetrics(options.getSerializer(), metricsEvents);
    envelopeItems.add(metricsItem);

    final BugTrackEnvelopeHeader envelopeHeader =
        new BugTrackEnvelopeHeader(null, options.getSdkVersion(), null);

    return new BugTrackEnvelope(envelopeHeader, envelopeItems);
  }

  private @NotNull BugTrackEnvelope buildEnvelope(
      final @NotNull BugTrackReplayEvent event,
      final @Nullable ReplayRecording replayRecording,
      final @Nullable TraceContext traceContext,
      final boolean cleanupReplayFolder) {
    final List<BugTrackEnvelopeItem> envelopeItems = new ArrayList<>();

    final BugTrackEnvelopeItem replayItem =
        BugTrackEnvelopeItem.fromReplay(
            options.getSerializer(),
            options.getLogger(),
            event,
            replayRecording,
            cleanupReplayFolder);
    envelopeItems.add(replayItem);
    final BugTrackId bugtrackId = event.getEventId();

    // SdkVersion from ReplayOptions defaults to SdkVersion from BugTrackOptions and can be
    // overwritten by the hybrid SDKs
    final BugTrackEnvelopeHeader envelopeHeader =
        new BugTrackEnvelopeHeader(
            bugtrackId, options.getSessionReplay().getSdkVersion(), traceContext);

    return new BugTrackEnvelope(envelopeHeader, envelopeItems);
  }

  private static boolean isErrored(final @NotNull BugTrackEvent event, final @NotNull Hint hint) {
    return event.isErrored() && !HintUtils.hasType(hint, NonErrored.class);
  }

  /**
   * Updates the session data based on the event, hint and scope data
   *
   * @param event the BugTrackEvent
   * @param hint the hint or null
   * @param scope the Scope or null
   */
  @TestOnly
  @Nullable
  Session updateSessionData(
      final @NotNull BugTrackEvent event, final @NotNull Hint hint, final @Nullable IScope scope) {
    Session clonedSession = null;

    if (HintUtils.shouldApplyScopeData(hint)) {
      if (scope != null) {
        clonedSession =
            scope.withSession(session -> {
              if (session != null) {
                Session.State status = null;
                if (event.isCrashed()) {
                  status = Session.State.Crashed;
                }

                boolean crashedOrErrored = false;
                if (Session.State.Crashed == status || isErrored(event, hint)) {
                  crashedOrErrored = true;
                }

                String userAgent = null;
                if (event.getRequest() != null && event.getRequest().getHeaders() != null) {
                  if (event.getRequest().getHeaders().containsKey("user-agent")) {
                    userAgent = event.getRequest().getHeaders().get("user-agent");
                  }
                }

                final Object bugtrackSdkHint = HintUtils.getBugTrackSdkHint(hint);
                @Nullable String abnormalMechanism = null;
                if (bugtrackSdkHint instanceof AbnormalExit) {
                  abnormalMechanism = ((AbnormalExit) bugtrackSdkHint).mechanism();
                  status = Session.State.Abnormal;
                }

                if (session.update(status, userAgent, crashedOrErrored, abnormalMechanism)) {
                  // if session terminated we can end it.
                  if (session.isTerminated()) {
                    session.end();
                  }
                }
              } else {
                options.getLogger().log(BugTrackLevel.INFO, "Session is null on scope.withSession");
              }
            });
      } else {
        options.getLogger().log(BugTrackLevel.INFO, "Scope is null on client.captureEvent");
      }
    }
    return clonedSession;
  }

  @ApiStatus.Internal
  @Override
  public void captureSession(final @NotNull Session session, final @Nullable Hint hint) {
    Objects.requireNonNull(session, "Session is required.");

    if (session.getRelease() == null || session.getRelease().isEmpty()) {
      options
          .getLogger()
          .log(BugTrackLevel.WARNING, "Sessions can't be captured without setting a release.");
      return;
    }

    BugTrackEnvelope envelope;
    try {
      envelope = BugTrackEnvelope.from(options.getSerializer(), session, options.getSdkVersion());
    } catch (IOException e) {
      options.getLogger().log(BugTrackLevel.ERROR, "Failed to capture session.", e);
      return;
    }

    captureEnvelope(envelope, hint);
  }

  @ApiStatus.Internal
  @Override
  public @NotNull BugTrackId captureEnvelope(
      final @NotNull BugTrackEnvelope envelope, @Nullable Hint hint) {
    Objects.requireNonNull(envelope, "BugTrackEnvelope is required.");

    if (hint == null) {
      hint = new Hint();
    }

    try {
      hint.clear();
      return sendEnvelope(envelope, hint);
    } catch (IOException e) {
      options.getLogger().log(BugTrackLevel.ERROR, "Failed to capture envelope.", e);
    }
    return BugTrackId.EMPTY_ID;
  }

  private @NotNull BugTrackId sendEnvelope(
      @NotNull final BugTrackEnvelope envelope, @Nullable final Hint hint) throws IOException {
    // captureEnvelope and captureCheckIn have no entry-level guard, so a callback that captures
    // one of those would recurse back into beforeEnvelopeCallback. In normal flow the guard is
    // already inactive by the time we get here (the before* callback has exited), so an active
    // guard means a callback triggered this send. Drop silently: a log here can re-enter through a
    // logging integration.
    if (BugTrackCallbackReentrancyGuard.isActive()) {
      return BugTrackId.EMPTY_ID;
    }

    final @Nullable BugTrackOptions.BeforeEnvelopeCallback beforeEnvelopeCallback =
        options.getBeforeEnvelopeCallback();
    if (beforeEnvelopeCallback != null) {
      try (final @NotNull IBugTrackLifecycleToken ignored = BugTrackCallbackReentrancyGuard.enter()) {
        beforeEnvelopeCallback.execute(envelope, hint);
      } catch (Throwable e) {
        options
            .getLogger()
            .log(BugTrackLevel.ERROR, "The BeforeEnvelope callback threw an exception.", e);
      }
    }

    BugTrackIntegrationPackageStorage.getInstance().checkForMixedVersions(options.getLogger());

    if (hint == null) {
      transport.send(envelope);
    } else {
      transport.send(envelope, hint);
    }
    final @Nullable BugTrackId id = envelope.getHeader().getEventId();
    return id != null ? id : BugTrackId.EMPTY_ID;
  }

  @Override
  public @NotNull BugTrackId captureTransaction(
      @NotNull BugTrackTransaction transaction,
      @Nullable TraceContext traceContext,
      final @Nullable IScope scope,
      @Nullable Hint hint,
      final @Nullable ProfilingTraceData profilingTraceData) {
    Objects.requireNonNull(transaction, "Transaction is required.");

    // Drop silently to prevent recursion; a log here can re-enter through a logging integration.
    if (BugTrackCallbackReentrancyGuard.isActive()) {
      return BugTrackId.EMPTY_ID;
    }

    if (hint == null) {
      hint = new Hint();
    }

    if (shouldApplyScopeData(transaction, hint)) {
      addScopeAttachmentsToHint(scope, hint);

      if (profilingTraceData != null && scope != null) {
        final @Nullable String scopeEnvironment = scope.getEnvironment();
        if (scopeEnvironment != null) {
          profilingTraceData.setEnvironment(scopeEnvironment);
        }
      }
    }

    options
        .getLogger()
        .log(BugTrackLevel.DEBUG, "Capturing transaction: %s", transaction.getEventId());

    if (TracingUtils.isIgnored(options.getIgnoredTransactions(), transaction.getTransaction())) {
      options
          .getLogger()
          .log(
              BugTrackLevel.DEBUG,
              "Transaction was dropped as transaction name %s is ignored",
              transaction.getTransaction());
      options
          .getClientReportRecorder()
          .recordLostEvent(DiscardReason.EVENT_PROCESSOR, DataCategory.Transaction);
      options
          .getClientReportRecorder()
          .recordLostEvent(
              DiscardReason.EVENT_PROCESSOR, DataCategory.Span, transaction.getSpans().size() + 1);
      return BugTrackId.EMPTY_ID;
    }

    BugTrackId bugtrackId = BugTrackId.EMPTY_ID;
    if (transaction.getEventId() != null) {
      bugtrackId = transaction.getEventId();
    }

    if (shouldApplyScopeData(transaction, hint)) {
      transaction = applyScope(transaction, scope, HintUtils.hasType(hint, Cached.class));

      if (transaction != null && scope != null) {
        transaction =
            processTransaction(
                transaction, hint, scope.getEventProcessors(), profilingTraceData != null);
      }

      if (transaction == null) {
        options.getLogger().log(BugTrackLevel.DEBUG, "Transaction was dropped by applyScope");
      }
    }

    if (transaction != null) {
      transaction =
          processTransaction(
              transaction, hint, options.getEventProcessors(), profilingTraceData != null);
    }

    if (transaction == null) {
      options.getLogger().log(BugTrackLevel.DEBUG, "Transaction was dropped by Event processors.");
      return BugTrackId.EMPTY_ID;
    }

    transaction = executeBeforeSendTransaction(transaction, hint, profilingTraceData != null);

    if (transaction == null) {
      options
          .getLogger()
          .log(BugTrackLevel.DEBUG, "Transaction was dropped by beforeSendTransaction.");
      return BugTrackId.EMPTY_ID;
    }

    try {
      final BugTrackEnvelope envelope =
          buildEnvelope(
              transaction,
              filterForTransaction(getAttachments(hint)),
              null,
              traceContext,
              profilingTraceData,
              hint.getEnvelopeItems());

      hint.clear();
      if (envelope != null) {
        bugtrackId = sendEnvelope(envelope, hint);
      }
    } catch (IOException | BugTrackEnvelopeException e) {
      options.getLogger().log(BugTrackLevel.WARNING, e, "Capturing transaction %s failed.", bugtrackId);
      // if there was an error capturing the event, we return an emptyId
      bugtrackId = BugTrackId.EMPTY_ID;
    }

    if (!bugtrackId.equals(BugTrackId.EMPTY_ID)) {
      final @Nullable SpanContext trace = transaction.getContexts().getTrace();
      if (trace != null) {
        options.getReplayController().registerTraceId(trace.getTraceId());
      }
      final @Nullable String segmentName = transaction.getTransaction();
      if (segmentName != null && !segmentName.isEmpty()) {
        options.getReplayController().registerSegmentName(segmentName);
      }
    }

    return bugtrackId;
  }

  @ApiStatus.Internal
  @Override
  public @NotNull BugTrackId captureProfileChunk(
      @NotNull ProfileChunk profileChunk, final @Nullable IScope scope) {
    Objects.requireNonNull(profileChunk, "profileChunk is required.");

    options
        .getLogger()
        .log(BugTrackLevel.DEBUG, "Capturing profile chunk: %s", profileChunk.getChunkId());

    if (scope != null) {
      final @Nullable String scopeEnvironment = scope.getEnvironment();
      if (scopeEnvironment != null) {
        profileChunk.setEnvironment(scopeEnvironment);
      }
    }

    @NotNull BugTrackId bugtrackId = profileChunk.getChunkId();
    final DebugMeta debugMeta = DebugMeta.buildDebugMeta(profileChunk.getDebugMeta(), options);
    if (debugMeta != null) {
      profileChunk.setDebugMeta(debugMeta);
    }

    // BeforeSend and EventProcessors are not supported at the moment for Profile Chunks

    try {
      final BugTrackEnvelopeItem envelopeItem;
      if (ProfileChunk.CONTENT_TYPE_PERFETTO.equals(profileChunk.getContentType())) {
        envelopeItem =
            BugTrackEnvelopeItem.fromPerfettoProfileChunk(profileChunk, options.getSerializer());
      } else {
        envelopeItem =
            BugTrackEnvelopeItem.fromProfileChunk(
                profileChunk, options.getSerializer(), options.getProfilerConverter());
      }
      final @NotNull BugTrackEnvelope envelope =
          new BugTrackEnvelope(
              new BugTrackEnvelopeHeader(bugtrackId, options.getSdkVersion(), null),
              Collections.singletonList(envelopeItem));
      bugtrackId = sendEnvelope(envelope, null);
    } catch (IOException | BugTrackEnvelopeException e) {
      options
          .getLogger()
          .log(BugTrackLevel.WARNING, e, "Capturing profile chunk %s failed.", bugtrackId);
      // if there was an error capturing the event, we return an emptyId
      bugtrackId = BugTrackId.EMPTY_ID;
    }

    return bugtrackId;
  }

  @Override
  public @NotNull BugTrackId captureCheckIn(
      @NotNull CheckIn checkIn, final @Nullable IScope scope, @Nullable Hint hint) {
    if (hint == null) {
      hint = new Hint();
    }

    if (shouldApplyScopeData(checkIn, hint)) {
      checkIn = applyScope(checkIn, scope);
    }

    if (checkIn.getEnvironment() == null) {
      checkIn.setEnvironment(options.getEnvironment());
    }

    if (checkIn.getRelease() == null) {
      checkIn.setRelease(options.getRelease());
    }

    if (CheckInUtils.isIgnored(options.getIgnoredCheckIns(), checkIn.getMonitorSlug())) {
      options
          .getLogger()
          .log(
              BugTrackLevel.DEBUG,
              "Check-in was dropped as slug %s is ignored",
              checkIn.getMonitorSlug());
      options
          .getClientReportRecorder()
          .recordLostEvent(DiscardReason.EVENT_PROCESSOR, DataCategory.Monitor);
      return BugTrackId.EMPTY_ID;
    }

    options.getLogger().log(BugTrackLevel.DEBUG, "Capturing check-in: %s", checkIn.getCheckInId());

    BugTrackId bugtrackId = checkIn.getCheckInId();

    try {
      final @Nullable TraceContext traceContext = getTraceContext(scope, hint, null);
      final @NotNull BugTrackEnvelope envelope = buildEnvelope(checkIn, traceContext);

      hint.clear();
      bugtrackId = sendEnvelope(envelope, hint);
    } catch (IOException e) {
      options.getLogger().log(BugTrackLevel.WARNING, e, "Capturing check-in %s failed.", bugtrackId);
      // if there was an error capturing the event, we return an emptyId
      bugtrackId = BugTrackId.EMPTY_ID;
    }

    return bugtrackId;
  }

  /**
   * Captures the feedback.
   *
   * @param feedback The feedback to send.
   * @param hint An optional hint to be applied to the event.
   * @param scope An optional scope to be applied to the event.
   * @return The Id (BugTrackId object) of the event
   */
  @Override
  public @NotNull BugTrackId captureFeedback(
      final @NotNull Feedback feedback, @Nullable Hint hint, final @NotNull IScope scope) {
    // Drop silently to prevent recursion; a log here can re-enter through a logging integration.
    if (BugTrackCallbackReentrancyGuard.isActive()) {
      return BugTrackId.EMPTY_ID;
    }

    BugTrackEvent event = new BugTrackEvent();
    event.getContexts().setFeedback(feedback);

    if (hint == null) {
      hint = new Hint();
    }

    if (feedback.getUrl() == null) {
      feedback.setUrl(scope.getScreen());
    }

    options.getLogger().log(BugTrackLevel.DEBUG, "Capturing feedback: %s", event.getEventId());

    if (shouldApplyScopeData(event, hint)) {
      // Event has already passed through here before it was cached
      // Going through again could be reading data that is no longer relevant
      // i.e proguard id, app version, threads
      event = applyFeedbackScope(event, scope, hint);

      if (event == null) {
        options.getLogger().log(BugTrackLevel.DEBUG, "Feedback was dropped by applyScope");
        return BugTrackId.EMPTY_ID;
      }
    }

    event = processFeedbackEvent(event, hint, options.getEventProcessors());

    if (event != null) {
      event = executeBeforeSendFeedback(event, hint);

      if (event == null) {
        options.getLogger().log(BugTrackLevel.DEBUG, "Event was dropped by beforeSend");
      }
    }

    if (event == null) {
      return BugTrackId.EMPTY_ID;
    }

    BugTrackId bugtrackId = BugTrackId.EMPTY_ID;
    if (event.getEventId() != null) {
      bugtrackId = event.getEventId();
    }

    // If feedback already has a replayId, we don't want to overwrite it.
    if (feedback.getReplayId() == null) {
      final @NotNull BugTrackId scopeReplayId = scope.getReplayId();
      final @NotNull BugTrackId capturedReplayId = options.getReplayController().captureReplay(false);
      final @NotNull BugTrackId replayId =
          !capturedReplayId.equals(BugTrackId.EMPTY_ID) ? capturedReplayId : scopeReplayId;
      if (!replayId.equals(BugTrackId.EMPTY_ID)) {
        feedback.setReplayId(replayId);
      }
    }

    try {
      final @Nullable TraceContext traceContext = getTraceContext(scope, hint, event);
      final List<Attachment> attachments = getAttachments(hint);
      final @Nullable BugTrackEnvelope envelope =
          buildEnvelope(event, attachments, null, traceContext, null, null);

      hint.clear();
      if (envelope != null) {
        bugtrackId = sendEnvelope(envelope, hint);
      }
    } catch (IOException | BugTrackEnvelopeException e) {
      options.getLogger().log(BugTrackLevel.WARNING, e, "Capturing feedback %s failed.", bugtrackId);

      // if there was an error capturing the event, we return an emptyId
      bugtrackId = BugTrackId.EMPTY_ID;
    }

    return bugtrackId;
  }

  private @Nullable TraceContext getTraceContext(
      final @Nullable IScope scope, final @NotNull Hint hint, final @Nullable BugTrackEvent event) {
    return getTraceContext(scope, hint, event, event != null ? event.getTransaction() : null);
  }

  private @Nullable TraceContext getTraceContext(
      final @Nullable IScope scope,
      final @NotNull Hint hint,
      final @Nullable BugTrackBaseEvent event,
      final @Nullable String txn) {
    @Nullable TraceContext traceContext = null;
    final boolean isBackfillable = HintUtils.hasType(hint, Backfillable.class);
    if (isBackfillable) {
      // for backfillable hint we synthesize Baggage from event values
      if (event != null) {
        final Baggage baggage = Baggage.fromEvent(event, txn, options);
        traceContext = baggage.toTraceContext();
      }
    } else if (scope != null) {
      final @Nullable ITransaction transaction = scope.getTransaction();
      if (transaction != null) {
        traceContext = transaction.traceContext();
      } else {
        final @NotNull PropagationContext propagationContext =
            TracingUtils.maybeUpdateBaggage(scope, options);
        traceContext = propagationContext.traceContext();
      }
    }
    return traceContext;
  }

  @ApiStatus.Experimental
  @Override
  public void captureLog(@Nullable BugTrackLogEvent logEvent, @Nullable IScope scope) {
    // Drop silently to prevent recursion; a log here can re-enter through a logging integration.
    if (BugTrackCallbackReentrancyGuard.isActive()) {
      return;
    }

    if (logEvent != null && scope != null) {
      logEvent = processLogEvent(logEvent, scope.getEventProcessors());
      if (logEvent == null) {
        return;
      }
    }

    if (logEvent != null) {
      logEvent = processLogEvent(logEvent, options.getEventProcessors());
      if (logEvent == null) {
        return;
      }
    }

    if (logEvent != null) {
      logEvent = executeBeforeSendLog(logEvent);

      if (logEvent == null) {
        options.getLogger().log(BugTrackLevel.DEBUG, "Log Event was dropped by beforeSendLog");
        return;
      }

      loggerBatchProcessor.add(logEvent);
    }
  }

  @ApiStatus.Internal
  @Override
  public void captureBatchedLogEvents(final @NotNull BugTrackLogEvents logEvents) {
    try {
      final @NotNull BugTrackEnvelope envelope = buildEnvelope(logEvents);
      sendEnvelope(envelope, null);
    } catch (IOException e) {
      options.getLogger().log(BugTrackLevel.WARNING, e, "Capturing logs failed.");
    }
  }

  @ApiStatus.Experimental
  @Override
  public void captureMetric(
      @Nullable BugTrackMetricsEvent metricsEvent,
      final @Nullable IScope scope,
      @Nullable Hint hint) {
    // Drop silently to prevent recursion; a log here can re-enter through a logging integration.
    if (BugTrackCallbackReentrancyGuard.isActive()) {
      return;
    }

    if (hint == null) {
      hint = new Hint();
    }

    if (metricsEvent != null && scope != null) {
      metricsEvent = processMetricsEvent(metricsEvent, scope.getEventProcessors(), hint);
      if (metricsEvent == null) {
        return;
      }
    }

    if (metricsEvent != null) {
      metricsEvent = processMetricsEvent(metricsEvent, options.getEventProcessors(), hint);
      if (metricsEvent == null) {
        return;
      }
    }

    if (metricsEvent != null) {
      metricsEvent = executeBeforeSendMetric(metricsEvent, hint);

      if (metricsEvent == null) {
        options
            .getLogger()
            .log(BugTrackLevel.DEBUG, "Metrics Event was dropped by beforeSendMetrics");
        return;
      }

      metricsBatchProcessor.add(metricsEvent);
    }
  }

  @ApiStatus.Internal
  @Override
  public void captureBatchedMetricsEvents(final @NotNull BugTrackMetricsEvents metricsEvents) {
    try {
      final @NotNull BugTrackEnvelope envelope = buildEnvelope(metricsEvents);
      sendEnvelope(envelope, null);
    } catch (IOException e) {
      options.getLogger().log(BugTrackLevel.WARNING, e, "Capturing metrics failed.");
    }
  }

  private @Nullable List<Attachment> filterForTransaction(@Nullable List<Attachment> attachments) {
    if (attachments == null) {
      return null;
    }

    List<Attachment> attachmentsToSend = new ArrayList<>();
    for (Attachment attachment : attachments) {
      if (attachment.isAddToTransactions()) {
        attachmentsToSend.add(attachment);
      }
    }

    return attachmentsToSend;
  }

  private @Nullable BugTrackEvent applyScope(
      @NotNull BugTrackEvent event, final @Nullable IScope scope, final @NotNull Hint hint) {
    if (scope != null) {
      applyScope(event, scope, HintUtils.hasType(hint, Cached.class));

      if (event.getTransaction() == null) {
        event.setTransaction(scope.getTransactionName());
      }
      if (event.getFingerprints() == null) {
        event.setFingerprints(scope.getFingerprint());
      }
      // Level from scope exceptionally take precedence over the event
      if (scope.getLevel() != null) {
        event.setLevel(scope.getLevel());
      }
      // Set trace data from active span to connect events with transactions
      final ISpan span = scope.getSpan();
      if (event.getContexts().getTrace() == null) {
        if (span == null) {
          event
              .getContexts()
              .setTrace(TransactionContext.fromPropagationContext(scope.getPropagationContext()));
        } else {
          event.getContexts().setTrace(span.getSpanContext());
        }
      }

      if (event.getContexts().getFeatureFlags() == null) {
        final @Nullable FeatureFlags featureFlags = scope.getFeatureFlags();
        if (featureFlags != null) {
          event.getContexts().setFeatureFlags(featureFlags);
        }
      }

      event = processEvent(event, hint, scope.getEventProcessors());
    }
    return event;
  }

  private @Nullable BugTrackEvent applyFeedbackScope(
      @NotNull BugTrackEvent event, final @NotNull IScope scope, final @NotNull Hint hint) {

    if (event.getEnvironment() == null) {
      event.setEnvironment(scope.getEnvironment());
    }
    if (event.getUser() == null) {
      event.setUser(scope.getUser());
    }
    if (event.getTags() == null) {
      event.setTags(scope.getTags());
    } else {
      for (Map.Entry<String, String> item : scope.getTags().entrySet()) {
        if (!event.getTags().containsKey(item.getKey())) {
          event.getTags().put(item.getKey(), item.getValue());
        }
      }
    }
    final Contexts contexts = event.getContexts();
    for (Map.Entry<String, Object> entry : new Contexts(scope.getContexts()).entrySet()) {
      if (!contexts.containsKey(entry.getKey())) {
        contexts.put(entry.getKey(), entry.getValue());
      }
    }
    // Set trace data from active span to connect events with transactions
    final ISpan span = scope.getSpan();
    if (event.getContexts().getTrace() == null) {
      if (span == null) {
        event
            .getContexts()
            .setTrace(TransactionContext.fromPropagationContext(scope.getPropagationContext()));
      } else {
        event.getContexts().setTrace(span.getSpanContext());
      }
    }

    event = processFeedbackEvent(event, hint, scope.getEventProcessors());
    return event;
  }

  private @NotNull CheckIn applyScope(@NotNull CheckIn checkIn, final @Nullable IScope scope) {
    if (scope != null) {
      if (checkIn.getEnvironment() == null) {
        checkIn.setEnvironment(scope.getEnvironment());
      }
      // Set trace data from active span to connect events with transactions
      final ISpan span = scope.getSpan();
      if (checkIn.getContexts().getTrace() == null) {
        if (span == null) {
          checkIn
              .getContexts()
              .setTrace(TransactionContext.fromPropagationContext(scope.getPropagationContext()));
        } else {
          checkIn.getContexts().setTrace(span.getSpanContext());
        }
      }
    }
    return checkIn;
  }

  private @NotNull BugTrackReplayEvent applyScope(
      final @NotNull BugTrackReplayEvent replayEvent, final @Nullable IScope scope) {
    // no breadcrumbs and extras for replay events
    if (scope != null) {
      if (replayEvent.getRequest() == null) {
        replayEvent.setRequest(scope.getRequest());
      }
      if (replayEvent.getUser() == null) {
        replayEvent.setUser(scope.getUser());
      }
      if (replayEvent.getEnvironment() == null) {
        replayEvent.setEnvironment(scope.getEnvironment());
      }
      if (replayEvent.getTags() == null) {
        replayEvent.setTags(scope.getTags());
      } else {
        for (Map.Entry<String, String> item : scope.getTags().entrySet()) {
          if (!replayEvent.getTags().containsKey(item.getKey())) {
            replayEvent.getTags().put(item.getKey(), item.getValue());
          }
        }
      }
      final Contexts contexts = replayEvent.getContexts();
      for (Map.Entry<String, Object> entry : new Contexts(scope.getContexts()).entrySet()) {
        if (!contexts.containsKey(entry.getKey())) {
          contexts.put(entry.getKey(), entry.getValue());
        }
      }

      // Set trace data from active span to connect replays with transactions
      final ISpan span = scope.getSpan();
      if (replayEvent.getContexts().getTrace() == null) {
        if (span == null) {
          replayEvent
              .getContexts()
              .setTrace(TransactionContext.fromPropagationContext(scope.getPropagationContext()));
        } else {
          replayEvent.getContexts().setTrace(span.getSpanContext());
        }
      }
    }
    return replayEvent;
  }

  private <T extends BugTrackBaseEvent> @NotNull T applyScope(
      final @NotNull T bugtrackBaseEvent, final @Nullable IScope scope, final boolean isCached) {
    if (scope != null) {
      if (bugtrackBaseEvent.getRequest() == null) {
        bugtrackBaseEvent.setRequest(scope.getRequest());
      }
      if (bugtrackBaseEvent.getUser() == null) {
        bugtrackBaseEvent.setUser(scope.getUser());
      }
      if (bugtrackBaseEvent.getEnvironment() == null) {
        bugtrackBaseEvent.setEnvironment(scope.getEnvironment());
      }
      if (bugtrackBaseEvent.getTags() == null) {
        bugtrackBaseEvent.setTags(scope.getTags());
      } else {
        for (Map.Entry<String, String> item : scope.getTags().entrySet()) {
          if (!bugtrackBaseEvent.getTags().containsKey(item.getKey())) {
            bugtrackBaseEvent.getTags().put(item.getKey(), item.getValue());
          }
        }
      }
      final List<Breadcrumb> eventBreadcrumbs = bugtrackBaseEvent.getBreadcrumbs();
      if (eventBreadcrumbs == null || eventBreadcrumbs.isEmpty()) {
        // A cached event comes from the outbox; its breadcrumbs (even if empty) belong to a
        // past session, so the current scope's breadcrumbs are unrelated and must not be applied.
        if (!isCached) {
          bugtrackBaseEvent.setBreadcrumbs(new ArrayList<>(scope.getBreadcrumbs()));
        }
      } else if (!isCached) {
        // A Cached event comes from the outbox and already carries its own breadcrumbs (e.g. native
        // events written by bugtrack-native). Appending the scope's breadcrumbs would duplicate them.
        sortBreadcrumbsByDate(bugtrackBaseEvent, scope.getBreadcrumbs());
      }
      if (bugtrackBaseEvent.getExtras() == null) {
        bugtrackBaseEvent.setExtras(scope.getExtras());
      } else {
        for (Map.Entry<String, Object> item : scope.getExtras().entrySet()) {
          if (!bugtrackBaseEvent.getExtras().containsKey(item.getKey())) {
            bugtrackBaseEvent.getExtras().put(item.getKey(), item.getValue());
          }
        }
      }
      final Contexts contexts = bugtrackBaseEvent.getContexts();
      for (Map.Entry<String, Object> entry : new Contexts(scope.getContexts()).entrySet()) {
        if (!contexts.containsKey(entry.getKey())) {
          contexts.put(entry.getKey(), entry.getValue());
        }
      }
    }
    return bugtrackBaseEvent;
  }

  private void sortBreadcrumbsByDate(
      final @NotNull BugTrackBaseEvent event, final @NotNull Collection<Breadcrumb> breadcrumbs) {
    final List<Breadcrumb> sortedBreadcrumbs = event.getBreadcrumbs();

    if (sortedBreadcrumbs != null && !breadcrumbs.isEmpty()) {
      sortedBreadcrumbs.addAll(breadcrumbs);
      Collections.sort(sortedBreadcrumbs);
    }
  }

  private @Nullable BugTrackEvent executeBeforeSend(
      @NotNull BugTrackEvent event, final @NotNull Hint hint) {
    final BugTrackOptions.BeforeSendCallback beforeSend = options.getBeforeSend();
    if (beforeSend != null) {
      try (final @NotNull IBugTrackLifecycleToken ignored = BugTrackCallbackReentrancyGuard.enter()) {
        event = beforeSend.execute(event, hint);
      } catch (Throwable e) {
        options
            .getLogger()
            .log(
                BugTrackLevel.ERROR,
                "The beforeSend callback threw an exception. Dropping event.",
                e);
        options
            .getClientReportRecorder()
            .recordLostEvent(DiscardReason.CALLBACK_ERROR, DataCategory.Error);
        return null;
      }
      if (event == null) {
        options
            .getClientReportRecorder()
            .recordLostEvent(DiscardReason.BEFORE_SEND, DataCategory.Error);
      }
    }
    return event;
  }

  private @Nullable BugTrackTransaction executeBeforeSendTransaction(
      @NotNull BugTrackTransaction transaction, final @NotNull Hint hint, final boolean hasProfile) {
    final BugTrackOptions.BeforeSendTransactionCallback beforeSendTransaction =
        options.getBeforeSendTransaction();
    if (beforeSendTransaction != null) {
      final int spanCountBeforeCallback = transaction.getSpans().size();
      try (final @NotNull IBugTrackLifecycleToken ignored = BugTrackCallbackReentrancyGuard.enter()) {
        transaction = beforeSendTransaction.execute(transaction, hint);
      } catch (Throwable e) {
        options
            .getLogger()
            .log(
                BugTrackLevel.ERROR,
                "The beforeSendTransaction callback threw an exception. Dropping transaction.",
                e);
        options
            .getClientReportRecorder()
            .recordLostEvent(DiscardReason.CALLBACK_ERROR, DataCategory.Transaction);
        options
            .getClientReportRecorder()
            .recordLostEvent(
                DiscardReason.CALLBACK_ERROR, DataCategory.Span, spanCountBeforeCallback + 1);
        if (hasProfile) {
          options
              .getClientReportRecorder()
              .recordLostEvent(DiscardReason.CALLBACK_ERROR, DataCategory.Profile);
        }
        return null;
      }

      if (transaction == null) {
        options
            .getClientReportRecorder()
            .recordLostEvent(DiscardReason.BEFORE_SEND, DataCategory.Transaction);
        options
            .getClientReportRecorder()
            .recordLostEvent(
                DiscardReason.BEFORE_SEND, DataCategory.Span, spanCountBeforeCallback + 1);
        if (hasProfile) {
          options
              .getClientReportRecorder()
              .recordLostEvent(DiscardReason.BEFORE_SEND, DataCategory.Profile);
        }
      } else {
        final int spanCountAfterCallback = transaction.getSpans().size();
        if (spanCountAfterCallback < spanCountBeforeCallback) {
          final int droppedSpanCount = spanCountBeforeCallback - spanCountAfterCallback;
          options
              .getLogger()
              .log(
                  BugTrackLevel.DEBUG,
                  "%d spans were dropped by beforeSendTransaction.",
                  droppedSpanCount);
          options
              .getClientReportRecorder()
              .recordLostEvent(DiscardReason.BEFORE_SEND, DataCategory.Span, droppedSpanCount);
        }
      }
    }
    return transaction;
  }

  private @Nullable BugTrackEvent executeBeforeSendFeedback(
      @NotNull BugTrackEvent event, final @NotNull Hint hint) {
    final BugTrackOptions.BeforeSendCallback beforeSendFeedback = options.getBeforeSendFeedback();
    if (beforeSendFeedback != null) {
      try (final @NotNull IBugTrackLifecycleToken ignored = BugTrackCallbackReentrancyGuard.enter()) {
        event = beforeSendFeedback.execute(event, hint);
      } catch (Throwable e) {
        options
            .getLogger()
            .log(
                BugTrackLevel.ERROR,
                "The beforeSendFeedback callback threw an exception. Dropping feedback.",
                e);
        options
            .getClientReportRecorder()
            .recordLostEvent(DiscardReason.CALLBACK_ERROR, DataCategory.Feedback);
        return null;
      }
      if (event == null) {
        options
            .getClientReportRecorder()
            .recordLostEvent(DiscardReason.BEFORE_SEND, DataCategory.Feedback);
      }
    }
    return event;
  }

  private @Nullable BugTrackReplayEvent executeBeforeSendReplay(
      @NotNull BugTrackReplayEvent event, final @NotNull Hint hint) {
    final BugTrackOptions.BeforeSendReplayCallback beforeSendReplay = options.getBeforeSendReplay();
    if (beforeSendReplay != null) {
      try (final @NotNull IBugTrackLifecycleToken ignored = BugTrackCallbackReentrancyGuard.enter()) {
        event = beforeSendReplay.execute(event, hint);
      } catch (Throwable e) {
        options
            .getLogger()
            .log(
                BugTrackLevel.ERROR,
                "The beforeSendReplay callback threw an exception. Dropping replay event.",
                e);
        options
            .getClientReportRecorder()
            .recordLostEvent(DiscardReason.CALLBACK_ERROR, DataCategory.Replay);
        return null;
      }
      if (event == null) {
        options
            .getClientReportRecorder()
            .recordLostEvent(DiscardReason.BEFORE_SEND, DataCategory.Replay);
      }
    }
    return event;
  }

  private @Nullable BugTrackLogEvent executeBeforeSendLog(@NotNull BugTrackLogEvent event) {
    final BugTrackOptions.Logs.BeforeSendLogCallback beforeSendLog =
        options.getLogs().getBeforeSend();
    if (beforeSendLog != null) {
      final @NotNull BugTrackLogEvent eventBeforeCallback = event;
      try (final @NotNull IBugTrackLifecycleToken ignored = BugTrackCallbackReentrancyGuard.enter()) {
        event = beforeSendLog.execute(event);
      } catch (Throwable e) {
        options
            .getLogger()
            .log(
                BugTrackLevel.ERROR,
                "The beforeSendLog callback threw an exception. Dropping log event.",
                e);
        recordLostLogEvent(DiscardReason.CALLBACK_ERROR, eventBeforeCallback);
        return null;
      }
      if (event == null) {
        recordLostLogEvent(DiscardReason.BEFORE_SEND, eventBeforeCallback);
      }
    }
    return event;
  }

  private @Nullable BugTrackMetricsEvent executeBeforeSendMetric(
      @NotNull BugTrackMetricsEvent event, final @NotNull Hint hint) {
    final BugTrackOptions.Metrics.BeforeSendMetricCallback beforeSendMetric =
        options.getMetrics().getBeforeSend();
    if (beforeSendMetric != null) {
      final @NotNull BugTrackMetricsEvent eventBeforeCallback = event;
      try (final @NotNull IBugTrackLifecycleToken ignored = BugTrackCallbackReentrancyGuard.enter()) {
        event = beforeSendMetric.execute(event, hint);
      } catch (Throwable e) {
        options
            .getLogger()
            .log(
                BugTrackLevel.ERROR,
                "The beforeSendMetric callback threw an exception. Dropping metrics event.",
                e);
        recordLostMetricsEvent(DiscardReason.CALLBACK_ERROR, eventBeforeCallback);
        return null;
      }
      if (event == null) {
        recordLostMetricsEvent(DiscardReason.BEFORE_SEND, eventBeforeCallback);
      }
    }
    return event;
  }

  @Override
  public void close() {
    close(false);
  }

  @Override
  public void close(final boolean isRestarting) {
    options.getLogger().log(BugTrackLevel.INFO, "Closing BugTrackClient.");
    try {
      flush(isRestarting ? 0 : options.getShutdownTimeoutMillis());
      loggerBatchProcessor.close(isRestarting);
      metricsBatchProcessor.close(isRestarting);
      transport.close(isRestarting);
    } catch (IOException e) {
      options
          .getLogger()
          .log(BugTrackLevel.WARNING, "Failed to close the connection to the BugTrack Server.", e);
    }
    for (EventProcessor eventProcessor : options.getEventProcessors()) {
      if (eventProcessor instanceof Closeable) {
        try {
          ((Closeable) eventProcessor).close();
        } catch (IOException e) {
          options
              .getLogger()
              .log(
                  BugTrackLevel.WARNING,
                  "Failed to close the event processor {}.",
                  eventProcessor,
                  e);
        }
      }
    }
    enabled = false;
  }

  @Override
  public void flush(final long timeoutMillis) {
    loggerBatchProcessor.flush(timeoutMillis);
    metricsBatchProcessor.flush(timeoutMillis);
    transport.flush(timeoutMillis);
  }

  @Override
  public @Nullable RateLimiter getRateLimiter() {
    return transport.getRateLimiter();
  }

  @Override
  public boolean isHealthy() {
    return transport.isHealthy();
  }

  private boolean sample() {
    final @Nullable Random random = options.getSampleRate() == null ? null : BugTrackRandom.current();
    // https://docs.bugtrack.io/development/sdk-dev/features/#event-sampling
    if (options.getSampleRate() != null && random != null) {
      final double sampling = options.getSampleRate();
      return !(sampling < random.nextDouble()); // bad luck
    }
    return true;
  }
}
