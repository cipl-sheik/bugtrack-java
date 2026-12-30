package com.ciplnew.bugtracking;

import static com.ciplnew.bugtracking.BugTrackLevel.ERROR;
import static com.ciplnew.bugtracking.cache.EnvelopeCache.PREFIX_CURRENT_SESSION_FILE;
import static com.ciplnew.bugtracking.cache.EnvelopeCache.PREFIX_PREVIOUS_SESSION_FILE;

import com.ciplnew.bugtracking.cache.EnvelopeCache;
import com.ciplnew.bugtracking.hints.Flushable;
import com.ciplnew.bugtracking.hints.Resettable;
import com.ciplnew.bugtracking.hints.Retryable;
import com.ciplnew.bugtracking.hints.SubmissionResult;
import com.ciplnew.bugtracking.protocol.BugTrackId;
import com.ciplnew.bugtracking.protocol.BugTrackTransaction;
import com.ciplnew.bugtracking.util.CollectionUtils;
import com.ciplnew.bugtracking.util.HintUtils;
import com.ciplnew.bugtracking.util.LogUtils;
import com.ciplnew.bugtracking.util.Objects;
import com.ciplnew.bugtracking.util.SampleRateUtils;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@ApiStatus.Internal
public final class OutboxSender extends DirectoryProcessor implements IEnvelopeSender {

  @SuppressWarnings("CharsetObjectCanBeUsed")
  private static final Charset UTF_8 = Charset.forName("UTF-8");

  private final @NotNull IScopes scopes;
  private final @NotNull IEnvelopeReader envelopeReader;
  private final @NotNull ISerializer serializer;
  private final @NotNull ILogger logger;

  public OutboxSender(
      final @NotNull IScopes scopes,
      final @NotNull IEnvelopeReader envelopeReader,
      final @NotNull ISerializer serializer,
      final @NotNull ILogger logger,
      final long flushTimeoutMillis,
      final int maxQueueSize) {
    super(scopes, logger, flushTimeoutMillis, maxQueueSize);
    this.scopes = Objects.requireNonNull(scopes, "Scopes are required.");
    this.envelopeReader = Objects.requireNonNull(envelopeReader, "Envelope reader is required.");
    this.serializer = Objects.requireNonNull(serializer, "Serializer is required.");
    this.logger = Objects.requireNonNull(logger, "Logger is required.");
  }

  @Override
  protected void processFile(final @NotNull File file, @NotNull Hint hint) {
    Objects.requireNonNull(file, "File is required.");

    if (!isRelevantFileName(file.getName())) {
      logger.log(BugTrackLevel.DEBUG, "File '%s' should be ignored.", file.getAbsolutePath());
      return;
    }

    try (final InputStream stream = new BufferedInputStream(new FileInputStream(file))) {
      final BugTrackEnvelope envelope = envelopeReader.read(stream);
      if (envelope == null) {
        logger.log(
            BugTrackLevel.ERROR,
            "Stream from path %s resulted in a null envelope.",
            file.getAbsolutePath());
      } else {
        processEnvelope(envelope, hint);
        logger.log(BugTrackLevel.DEBUG, "File '%s' is done.", file.getAbsolutePath());
      }
    } catch (IOException e) {
      logger.log(BugTrackLevel.ERROR, "Error processing envelope.", e);
    } finally {
      HintUtils.runIfHasTypeLogIfNot(
          hint,
          Retryable.class,
          logger,
          retryable -> {
            if (!retryable.isRetry()) {
              try {
                if (!file.delete()) {
                  logger.log(BugTrackLevel.ERROR, "Failed to delete: %s", file.getAbsolutePath());
                }
              } catch (RuntimeException e) {
                logger.log(BugTrackLevel.ERROR, e, "Failed to delete: %s", file.getAbsolutePath());
              }
            }
          });
    }
  }

  @Override
  protected boolean isRelevantFileName(final @Nullable String fileName) {
    // ignore current.envelope
    return fileName != null
        && !fileName.startsWith(PREFIX_CURRENT_SESSION_FILE)
        && !fileName.startsWith(PREFIX_PREVIOUS_SESSION_FILE)
        && !fileName.startsWith(EnvelopeCache.STARTUP_CRASH_MARKER_FILE);
    // TODO: Use an extension to filter out relevant files
  }

  @Override
  public void processEnvelopeFile(@NotNull String path, @NotNull Hint hint) {
    Objects.requireNonNull(path, "Path is required.");

    processFile(new File(path), hint);
  }

  private void processEnvelope(final @NotNull BugTrackEnvelope envelope, final @NotNull Hint hint)
      throws IOException {
    logger.log(
        BugTrackLevel.DEBUG,
        "Processing Envelope with %d item(s)",
        CollectionUtils.size(envelope.getItems()));
    int currentItem = 0;

    // With exactly one event, transaction or feedback, its attachments travel as raw items in its
    // envelope, so they keep all bytes and headers and get dropped together with it. With zero or
    // several parents the owner is ambiguous, so attachments keep the per-item path.
    int parentCount = 0;
    final List<BugTrackEnvelopeItem> attachmentItems = new ArrayList<>();
    for (final BugTrackEnvelopeItem item : envelope.getItems()) {
      final @Nullable BugTrackEnvelopeItemHeader header = item.getHeader();
      if (header == null) {
        continue;
      }
      if (BugTrackItemType.Event.equals(header.getType())
          || BugTrackItemType.Transaction.equals(header.getType())
          || BugTrackItemType.Feedback.equals(header.getType())) {
        parentCount++;
      } else if (BugTrackItemType.Attachment.equals(header.getType())) {
        attachmentItems.add(item);
      }
    }
    final boolean hasSingleParent = parentCount == 1;
    if (hasSingleParent) {
      dropOversizedAttachments(attachmentItems);
    }
    final @Nullable List<BugTrackEnvelopeItem> groupedAttachments =
        hasSingleParent && !attachmentItems.isEmpty() ? attachmentItems : null;

    for (final BugTrackEnvelopeItem item : envelope.getItems()) {
      currentItem++;

      if (item.getHeader() == null) {
        logger.log(BugTrackLevel.ERROR, "Item %d has no header", currentItem);
        continue;
      }
      if (hasSingleParent && BugTrackItemType.Attachment.equals(item.getHeader().getType())) {
        // Even an invalid, filtered, or oversized-attachment parent owns these attachments. Never
        // send them on their own.
        continue;
      }
      if (BugTrackItemType.Event.equals(item.getHeader().getType())) {
        try (final Reader eventReader =
            new BufferedReader(
                new InputStreamReader(new ByteArrayInputStream(item.getData()), UTF_8))) {
          BugTrackEvent event = serializer.deserialize(eventReader, BugTrackEvent.class);
          if (event == null) {
            logEnvelopeItemNull(item, currentItem);
          } else {
            if (event.getSdk() != null) {
              HintUtils.setIsFromHybridSdk(hint, event.getSdk().getName());
            }
            if (envelope.getHeader().getEventId() != null
                && !envelope.getHeader().getEventId().equals(event.getEventId())) {
              logUnexpectedEventId(envelope, event.getEventId(), currentItem);
              continue;
            }
            try {
              hint.setEnvelopeItems(groupedAttachments);
              scopes.captureEvent(event, hint);
            } finally {
              hint.setEnvelopeItems(null);
            }
            logItemCaptured(currentItem);

            if (!waitFlush(hint)) {
              logTimeout(event.getEventId());
              break;
            }
          }
        } catch (Throwable e) {
          logger.log(ERROR, "Item failed to process.", e);
        }
      } else if (BugTrackItemType.Transaction.equals(item.getHeader().getType())) {
        try (final Reader reader =
            new BufferedReader(
                new InputStreamReader(new ByteArrayInputStream(item.getData()), UTF_8))) {

          final BugTrackTransaction transaction =
              serializer.deserialize(reader, BugTrackTransaction.class);
          if (transaction == null) {
            logEnvelopeItemNull(item, currentItem);
          } else {
            if (envelope.getHeader().getEventId() != null
                && !envelope.getHeader().getEventId().equals(transaction.getEventId())) {
              logUnexpectedEventId(envelope, transaction.getEventId(), currentItem);
              continue;
            }

            // if there is no trace context header we also won't send it to BugTrack
            final @Nullable TraceContext traceContext = envelope.getHeader().getTraceContext();
            if (transaction.getContexts().getTrace() != null) {
              // Hint: Set sampling decision in order for the transaction not to be dropped, as this
              // is a transient property.
              transaction
                  .getContexts()
                  .getTrace()
                  .setSamplingDecision(extractSamplingDecision(traceContext));
            }
            try {
              hint.setEnvelopeItems(groupedAttachments);
              scopes.captureTransaction(transaction, traceContext, hint);
            } finally {
              hint.setEnvelopeItems(null);
            }
            logItemCaptured(currentItem);

            if (!waitFlush(hint)) {
              logTimeout(transaction.getEventId());
              break;
            }
          }
        } catch (Throwable e) {
          logger.log(ERROR, "Item failed to process.", e);
        }
      } else {
        // send unknown item types over the wire. Feedback is not processed here, so its
        // attachments simply join it in the same envelope.
        final List<BugTrackEnvelopeItem> items = new ArrayList<>();
        items.add(item);
        if (groupedAttachments != null
            && BugTrackItemType.Feedback.equals(item.getHeader().getType())) {
          items.addAll(groupedAttachments);
        }
        final BugTrackEnvelope newEnvelope =
            new BugTrackEnvelope(
                envelope.getHeader().getEventId(), envelope.getHeader().getSdkVersion(), items);
        scopes.captureEnvelope(newEnvelope, hint);
        logger.log(
            BugTrackLevel.DEBUG,
            "%s item %d is being captured.",
            item.getHeader().getType().getItemType(),
            currentItem);

        if (!waitFlush(hint)) {
          logger.log(
              BugTrackLevel.WARNING,
              "Timed out waiting for item type submission: %s",
              item.getHeader().getType().getItemType());
          break;
        }
      }

      final Object bugtrackSdkHint = HintUtils.getBugTrackSdkHint(hint);
      if (bugtrackSdkHint instanceof SubmissionResult) {
        if (!((SubmissionResult) bugtrackSdkHint).isSuccess()) {
          // Failed to send an item of the envelope: Stop attempting to send the rest (an attachment
          // without the event that created it isn't useful)
          logger.log(
              BugTrackLevel.WARNING,
              "Envelope had a failed capture at item %d. No more items will be sent.",
              currentItem);
          break;
        }
      }

      // reset the Hint to its initial state as we use it multiple times.
      HintUtils.runIfHasType(hint, Resettable.class, resettable -> resettable.reset());
    }
  }

  private @NotNull TracesSamplingDecision extractSamplingDecision(
      final @Nullable TraceContext traceContext) {
    if (traceContext != null) {
      final @Nullable String sampleRateString = traceContext.getSampleRate();
      if (sampleRateString != null) {
        try {
          final Double sampleRate = Double.parseDouble(sampleRateString);
          if (!SampleRateUtils.isValidTracesSampleRate(sampleRate, false)) {
            logger.log(
                BugTrackLevel.ERROR,
                "Invalid sample rate parsed from TraceContext: %s",
                sampleRateString);
          } else {
            final @Nullable String sampleRandString = traceContext.getSampleRand();
            if (sampleRandString != null) {
              final Double sampleRand = Double.parseDouble(sampleRandString);
              if (SampleRateUtils.isValidTracesSampleRate(sampleRand, false)) {
                return new TracesSamplingDecision(true, sampleRate, sampleRand);
              }
            }

            return SampleRateUtils.backfilledSampleRand(
                new TracesSamplingDecision(true, sampleRate));
          }
        } catch (Exception e) {
          logger.log(
              BugTrackLevel.ERROR,
              "Unable to parse sample rate from TraceContext: %s",
              sampleRateString);
        }
      }
    }

    return new TracesSamplingDecision(true);
  }

  private void dropOversizedAttachments(final @NotNull List<BugTrackEnvelopeItem> attachmentItems) {
    if (attachmentItems.isEmpty()) {
      return;
    }
    final @Nullable BugTrackOptions options = scopes.getOptions();
    if (options == null) {
      return;
    }
    final long maxAttachmentSize = options.getMaxAttachmentSize();
    final Iterator<BugTrackEnvelopeItem> iterator = attachmentItems.iterator();
    while (iterator.hasNext()) {
      final BugTrackEnvelopeItemHeader header = iterator.next().getHeader();
      final int size = header.getLength();
      if (size > maxAttachmentSize) {
        logger.log(
            BugTrackLevel.ERROR,
            "Dropping attachment with filename '%s', because the size of the passed bytes"
                + " with %d bytes is bigger than the maximum allowed attachment size of"
                + " %d bytes.",
            header.getFileName(),
            size,
            maxAttachmentSize);
        iterator.remove();
      }
    }
  }

  private void logEnvelopeItemNull(final @NotNull BugTrackEnvelopeItem item, int itemIndex) {
    logger.log(
        BugTrackLevel.ERROR,
        "Item %d of type %s returned null by the parser.",
        itemIndex,
        item.getHeader().getType());
  }

  private void logUnexpectedEventId(
      final @NotNull BugTrackEnvelope envelope, final @Nullable BugTrackId eventId, int itemIndex) {
    logger.log(
        BugTrackLevel.ERROR,
        "Item %d of has a different event id (%s) to the envelope header (%s)",
        itemIndex,
        envelope.getHeader().getEventId(),
        eventId);
  }

  private void logItemCaptured(int itemIndex) {
    logger.log(BugTrackLevel.DEBUG, "Item %d is being captured.", itemIndex);
  }

  private void logTimeout(final @Nullable BugTrackId eventId) {
    logger.log(BugTrackLevel.WARNING, "Timed out waiting for event id submission: %s", eventId);
  }

  private boolean waitFlush(final @NotNull Hint hint) {
    @Nullable Object bugtrackSdkHint = HintUtils.getBugTrackSdkHint(hint);
    if (bugtrackSdkHint instanceof Flushable) {
      return ((Flushable) bugtrackSdkHint).waitFlush();
    } else {
      LogUtils.logNotInstanceOf(Flushable.class, bugtrackSdkHint, logger);
    }
    return true;
  }
}
