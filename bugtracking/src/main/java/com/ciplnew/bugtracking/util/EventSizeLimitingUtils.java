package com.ciplnew.bugtracking.util;

import static com.ciplnew.bugtracking.BugTrackOptions.MAX_EVENT_SIZE_BYTES;

import com.ciplnew.bugtracking.Breadcrumb;
import com.ciplnew.bugtracking.Hint;
import com.ciplnew.bugtracking.BugTrackEvent;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.protocol.BugTrackException;
import com.ciplnew.bugtracking.protocol.BugTrackStackFrame;
import com.ciplnew.bugtracking.protocol.BugTrackStackTrace;
import com.ciplnew.bugtracking.protocol.BugTrackThread;
import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Utility class that limits event size to 1MB by incrementally dropping fields when the event
 * exceeds the limit.
 */
@ApiStatus.Internal
public final class EventSizeLimitingUtils {

  private static final int MAX_FRAMES_PER_STACK = 500;
  private static final int FRAMES_PER_SIDE = MAX_FRAMES_PER_STACK / 2;

  private EventSizeLimitingUtils() {}

  /**
   * Limits the size of an event by incrementally dropping fields when it exceeds the limit.
   *
   * @param event the event to limit
   * @param hint the hint
   * @param options the BugTrackOptions
   * @return the potentially reduced event
   */
  public static @Nullable BugTrackEvent limitEventSize(
      final @NotNull BugTrackEvent event,
      final @NotNull Hint hint,
      final @NotNull BugTrackOptions options) {
    try {
      if (!options.isEnableEventSizeLimiting()) {
        return event;
      }

      if (isSizeOk(event, options)) {
        return event;
      }

      options
          .getLogger()
          .log(
              BugTrackLevel.INFO,
              "Event %s exceeds %d bytes limit. Reducing size by dropping fields.",
              event.getEventId(),
              MAX_EVENT_SIZE_BYTES);

      @NotNull BugTrackEvent reducedEvent = event;

      final @Nullable BugTrackOptions.OnOversizedEventCallback callback =
          options.getOnOversizedEvent();
      if (callback != null) {
        try {
          reducedEvent = callback.execute(reducedEvent, hint);
          if (isSizeOk(reducedEvent, options)) {
            return reducedEvent;
          }
        } catch (Throwable e) {
          options
              .getLogger()
              .log(
                  BugTrackLevel.ERROR,
                  "The onOversizedEvent callback threw an exception. It will be ignored and automatic reduction will continue.",
                  e);
          reducedEvent = event;
        }
      }

      reducedEvent = removeAllBreadcrumbs(reducedEvent, options);
      if (isSizeOk(reducedEvent, options)) {
        return reducedEvent;
      }

      reducedEvent = truncateStackFrames(reducedEvent, options);
      if (!isSizeOk(reducedEvent, options)) {
        options
            .getLogger()
            .log(
                BugTrackLevel.WARNING,
                "Event %s still exceeds size limit after reducing all fields. Event may be rejected by server.",
                event.getEventId());
      }

      return reducedEvent;
    } catch (Throwable e) {
      options
          .getLogger()
          .log(
              BugTrackLevel.ERROR,
              "An error occurred while limiting event size. Event will be sent as-is.",
              e);
      return event;
    }
  }

  private static boolean isSizeOk(
      final @NotNull BugTrackEvent event, final @NotNull BugTrackOptions options) {
    final long size =
        JsonSerializationUtils.byteSizeOf(options.getSerializer(), options.getLogger(), event);
    return size <= MAX_EVENT_SIZE_BYTES;
  }

  private static @NotNull BugTrackEvent removeAllBreadcrumbs(
      final @NotNull BugTrackEvent event, final @NotNull BugTrackOptions options) {
    final @Nullable List<Breadcrumb> breadcrumbs = event.getBreadcrumbs();
    if (breadcrumbs != null && !breadcrumbs.isEmpty()) {
      event.setBreadcrumbs(null);
      options
          .getLogger()
          .log(
              BugTrackLevel.DEBUG,
              "Removed breadcrumbs to reduce size of event %s",
              event.getEventId());
    }
    return event;
  }

  private static @NotNull BugTrackEvent truncateStackFrames(
      final @NotNull BugTrackEvent event, final @NotNull BugTrackOptions options) {
    final @Nullable List<BugTrackException> exceptions = event.getExceptions();
    if (exceptions != null) {
      for (final @NotNull BugTrackException exception : exceptions) {
        final @Nullable BugTrackStackTrace stacktrace = exception.getStacktrace();
        if (stacktrace != null) {
          truncateStackFramesInStackTrace(
              stacktrace, event, options, "Truncated exception stack frames of event %s");
        }
      }
    }

    final @Nullable List<BugTrackThread> threads = event.getThreads();
    if (threads != null) {
      for (final BugTrackThread thread : threads) {
        final @Nullable BugTrackStackTrace stacktrace = thread.getStacktrace();
        if (stacktrace != null) {
          truncateStackFramesInStackTrace(
              stacktrace, event, options, "Truncated thread stack frames for event %s");
        }
      }
    }

    return event;
  }

  private static void truncateStackFramesInStackTrace(
      final @NotNull BugTrackStackTrace stacktrace,
      final @NotNull BugTrackEvent event,
      final @NotNull BugTrackOptions options,
      final @NotNull String logMessage) {
    final @Nullable List<BugTrackStackFrame> frames = stacktrace.getFrames();
    if (frames != null && frames.size() > MAX_FRAMES_PER_STACK) {
      final @NotNull List<BugTrackStackFrame> truncatedFrames = new ArrayList<>(MAX_FRAMES_PER_STACK);
      truncatedFrames.addAll(frames.subList(0, FRAMES_PER_SIDE));
      truncatedFrames.addAll(frames.subList(frames.size() - FRAMES_PER_SIDE, frames.size()));
      stacktrace.setFrames(truncatedFrames);
      options.getLogger().log(BugTrackLevel.DEBUG, logMessage, event.getEventId());
    }
  }
}
