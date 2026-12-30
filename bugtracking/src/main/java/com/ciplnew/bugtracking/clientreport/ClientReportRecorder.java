package com.ciplnew.bugtracking.clientreport;

import com.ciplnew.bugtracking.DataCategory;
import com.ciplnew.bugtracking.DateUtils;
import com.ciplnew.bugtracking.BugTrackEnvelope;
import com.ciplnew.bugtracking.BugTrackEnvelopeItem;
import com.ciplnew.bugtracking.BugTrackItemType;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.protocol.BugTrackSpan;
import com.ciplnew.bugtracking.protocol.BugTrackTransaction;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@ApiStatus.Internal
public final class ClientReportRecorder implements IClientReportRecorder {

  private final @NotNull IClientReportStorage storage;
  private final @NotNull BugTrackOptions options;

  public ClientReportRecorder(@NotNull BugTrackOptions options) {
    this.options = options;
    this.storage = new AtomicClientReportStorage();
  }

  @Override
  public @NotNull BugTrackEnvelope attachReportToEnvelope(@NotNull BugTrackEnvelope envelope) {
    @Nullable ClientReport clientReport = resetCountsAndGenerateClientReport();
    if (clientReport == null) {
      return envelope;
    }

    try {
      options.getLogger().log(BugTrackLevel.DEBUG, "Attaching client report to envelope.");

      final List<BugTrackEnvelopeItem> items = new ArrayList<>();

      for (final BugTrackEnvelopeItem item : envelope.getItems()) {
        items.add(item);
      }

      items.add(BugTrackEnvelopeItem.fromClientReport(options.getSerializer(), clientReport));

      return new BugTrackEnvelope(envelope.getHeader(), items);
    } catch (Throwable e) {
      options.getLogger().log(BugTrackLevel.ERROR, e, "Unable to attach client report to envelope.");
      return envelope;
    }
  }

  @Override
  public void recordLostEnvelope(@NotNull DiscardReason reason, @Nullable BugTrackEnvelope envelope) {
    if (envelope == null) {
      return;
    }

    try {
      for (final BugTrackEnvelopeItem item : envelope.getItems()) {
        recordLostEnvelopeItem(reason, item);
      }
    } catch (Throwable e) {
      options.getLogger().log(BugTrackLevel.ERROR, e, "Unable to record lost envelope.");
    }
  }

  @Override
  public void recordLostEnvelopeItem(
      @NotNull DiscardReason reason, @Nullable BugTrackEnvelopeItem envelopeItem) {
    if (envelopeItem == null) {
      return;
    }

    try {
      final @NotNull BugTrackItemType itemType = envelopeItem.getHeader().getType();
      if (BugTrackItemType.ClientReport.equals(itemType)) {
        try {
          final ClientReport clientReport = envelopeItem.getClientReport(options.getSerializer());
          restoreCountsFromClientReport(clientReport);
        } catch (Exception e) {
          options
              .getLogger()
              .log(BugTrackLevel.ERROR, "Unable to restore counts from previous client report.");
        }
      } else {
        final @NotNull DataCategory itemCategory = categoryFromItemType(itemType);
        if (itemCategory.equals(DataCategory.Transaction)) {
          final @Nullable BugTrackTransaction transaction =
              envelopeItem.getTransaction(options.getSerializer());
          if (transaction != null) {
            final @NotNull List<BugTrackSpan> spans = transaction.getSpans();
            // When a transaction is dropped, we also record its spans as dropped plus one,
            // since Relay extracts an additional span from the transaction.
            recordLostEventInternal(
                reason.getReason(), DataCategory.Span.getCategory(), spans.size() + 1L);
            executeOnDiscard(reason, DataCategory.Span, spans.size() + 1L);
          }
          recordLostEventInternal(reason.getReason(), itemCategory.getCategory(), 1L);
          executeOnDiscard(reason, itemCategory, 1L);
        } else if (itemCategory.equals(DataCategory.LogItem)) {
          final long count = itemCountFromHeader(envelopeItem);
          recordLostEventInternal(reason.getReason(), itemCategory.getCategory(), count);
          final long logBytes = envelopeItem.getData().length;
          recordLostEventInternal(reason.getReason(), DataCategory.LogByte.getCategory(), logBytes);
          executeOnDiscard(reason, itemCategory, count);
        } else if (itemCategory.equals(DataCategory.TraceMetric)) {
          final long count = itemCountFromHeader(envelopeItem);
          recordLostEventInternal(reason.getReason(), itemCategory.getCategory(), count);
          final long metricBytes = envelopeItem.getData().length;
          recordLostEventInternal(
              reason.getReason(), DataCategory.TraceMetricByte.getCategory(), metricBytes);
          executeOnDiscard(reason, itemCategory, count);
        } else if (itemCategory.equals(DataCategory.Span)) {
          // Batched span items (span streaming) aren't created by this SDK yet, but hybrid SDKs
          // like bugtrack-dart send them through it via InternalBugTrackSdk.captureEnvelope.
          final long count = itemCountFromHeader(envelopeItem);
          recordLostEventInternal(reason.getReason(), itemCategory.getCategory(), count);
          executeOnDiscard(reason, itemCategory, count);
        } else {
          recordLostEventInternal(reason.getReason(), itemCategory.getCategory(), 1L);
          executeOnDiscard(reason, itemCategory, 1L);
        }
      }
    } catch (Throwable e) {
      options.getLogger().log(BugTrackLevel.ERROR, e, "Unable to record lost envelope item.");
    }
  }

  @Override
  public void recordLostEvent(@NotNull DiscardReason reason, @NotNull DataCategory category) {
    recordLostEvent(reason, category, 1);
  }

  @Override
  public void recordLostEvent(
      @NotNull DiscardReason reason, @NotNull DataCategory category, long count) {
    try {
      recordLostEventInternal(reason.getReason(), category.getCategory(), count);
      executeOnDiscard(reason, category, count);
    } catch (Throwable e) {
      options.getLogger().log(BugTrackLevel.ERROR, e, "Unable to record lost event.");
    }
  }

  private void executeOnDiscard(
      @NotNull DiscardReason reason, @NotNull DataCategory category, @NotNull Long countToAdd) {
    if (options.getOnDiscard() != null) {
      try {
        options.getOnDiscard().execute(reason, category, countToAdd);
      } catch (Throwable e) {
        options.getLogger().log(BugTrackLevel.ERROR, "The onDiscard callback threw an exception.", e);
      }
    }
  }

  private void recordLostEventInternal(
      @NotNull String reason, @NotNull String category, @NotNull Long countToAdd) {
    final ClientReportKey key = new ClientReportKey(reason, category);
    storage.addCount(key, countToAdd);
  }

  // The number of items batched into a log, metric or span envelope item is stored in its header,
  // so we read it from there instead of deserializing the payload. Deserializing on the discard
  // path is expensive and, under sustained rate limiting, caused a CPU busy-loop (JAVA-662).
  private long itemCountFromHeader(final @NotNull BugTrackEnvelopeItem envelopeItem) {
    final @Nullable Integer itemCount = envelopeItem.getHeader().getItemCount();
    return itemCount != null ? itemCount : 1L;
  }

  @Nullable
  ClientReport resetCountsAndGenerateClientReport() {
    @SuppressWarnings("deprecation")
    final Date currentDate = DateUtils.getCurrentDateTime();
    final List<DiscardedEvent> discardedEvents = storage.resetCountsAndGet();

    if (discardedEvents.isEmpty()) {
      return null;
    } else {
      return new ClientReport(currentDate, discardedEvents);
    }
  }

  private void restoreCountsFromClientReport(@Nullable ClientReport clientReport) {
    if (clientReport == null) {
      return;
    }

    for (final DiscardedEvent discardedEvent : clientReport.getDiscardedEvents()) {
      recordLostEventInternal(
          discardedEvent.getReason(), discardedEvent.getCategory(), discardedEvent.getQuantity());
    }
  }

  private DataCategory categoryFromItemType(BugTrackItemType itemType) {
    if (BugTrackItemType.Event.equals(itemType)) {
      return DataCategory.Error;
    }
    if (BugTrackItemType.Session.equals(itemType)) {
      return DataCategory.Session;
    }
    if (BugTrackItemType.Transaction.equals(itemType)) {
      return DataCategory.Transaction;
    }
    if (BugTrackItemType.UserFeedback.equals(itemType)) {
      return DataCategory.UserReport;
    }
    if (BugTrackItemType.Feedback.equals(itemType)) {
      return DataCategory.Feedback;
    }
    if (BugTrackItemType.Profile.equals(itemType)) {
      return DataCategory.Profile;
    }
    if (BugTrackItemType.ProfileChunk.equals(itemType)) {
      return DataCategory.ProfileChunkUi;
    }
    if (BugTrackItemType.Attachment.equals(itemType)) {
      return DataCategory.Attachment;
    }
    if (BugTrackItemType.CheckIn.equals(itemType)) {
      return DataCategory.Monitor;
    }
    if (BugTrackItemType.ReplayVideo.equals(itemType)) {
      return DataCategory.Replay;
    }
    if (BugTrackItemType.Log.equals(itemType)) {
      return DataCategory.LogItem;
    }
    if (BugTrackItemType.Span.equals(itemType)) {
      return DataCategory.Span;
    }
    if (BugTrackItemType.TraceMetric.equals(itemType)) {
      return DataCategory.TraceMetric;
    }

    return DataCategory.Default;
  }
}
