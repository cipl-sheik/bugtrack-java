package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.hints.EventDropReason;
import com.ciplnew.bugtracking.internal.eventprocessor.BugTrackEventProcessor;
import com.ciplnew.bugtracking.protocol.BugTrackException;
import com.ciplnew.bugtracking.util.HintUtils;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * An event processor that deduplicates crash events of the same type that are simultaneously from
 * multiple threads. This can be the case for OutOfMemory errors or CursorWindowAllocationException,
 * basically any error related to allocating memory when it's low.
 */
public final class DeduplicateMultithreadedEventProcessor implements BugTrackEventProcessor {

  private final @NotNull Map<String, Long> processedEvents =
      Collections.synchronizedMap(new HashMap<>());

  private final @NotNull BugTrackOptions options;

  public DeduplicateMultithreadedEventProcessor(final @NotNull BugTrackOptions options) {
    this.options = options;
  }

  @Override
  public @Nullable BugTrackEvent process(final @NotNull BugTrackEvent event, final @NotNull Hint hint) {
    if (!HintUtils.hasType(hint, UncaughtExceptionHandlerIntegration.UncaughtExceptionHint.class)) {
      // only dedupe crashes coming from our exception handler, because custom errors/crashes might
      // be sent on purpose
      return event;
    }

    final BugTrackException exception = event.getUnhandledException();
    if (exception == null) {
      return event;
    }

    final String type = exception.getType();
    if (type == null) {
      return event;
    }

    final Long currentEventTid = exception.getThreadId();
    if (currentEventTid == null) {
      return event;
    }

    final Long tid = processedEvents.get(type);
    if (tid != null && !tid.equals(currentEventTid)) {
      options
          .getLogger()
          .log(
              BugTrackLevel.INFO,
              "Event %s has been dropped due to multi-threaded deduplication",
              event.getEventId());
      HintUtils.setEventDropReason(hint, EventDropReason.MULTITHREADED_DEDUPLICATION);
      return null;
    }
    processedEvents.put(type, currentEventTid);
    return event;
  }

  @Override
  public @Nullable Long getOrder() {
    return 7000L;
  }
}
