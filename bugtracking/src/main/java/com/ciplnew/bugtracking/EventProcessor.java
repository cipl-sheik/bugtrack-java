package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.protocol.BugTrackTransaction;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * An Event Processor that may mutate or drop an event. Runs for BugTrackEvent or BugTrackTransaction
 */
public interface EventProcessor {

  /**
   * May mutate or drop a BugTrackEvent
   *
   * @param event the BugTrackEvent
   * @param hint the Hint
   * @return the event itself, a mutated BugTrackEvent or null
   */
  @Nullable
  default BugTrackEvent process(@NotNull BugTrackEvent event, @NotNull Hint hint) {
    return event;
  }

  /**
   * May mutate or drop a BugTrackTransaction
   *
   * @param transaction the BugTrackTransaction
   * @param hint the Hint
   * @return the event itself, a mutated BugTrackTransaction or null
   */
  @Nullable
  default BugTrackTransaction process(@NotNull BugTrackTransaction transaction, @NotNull Hint hint) {
    return transaction;
  }

  /**
   * May mutate or drop a BugTrackEvent
   *
   * @param event the BugTrackEvent
   * @param hint the Hint
   * @return the event itself, a mutated BugTrackEvent or null
   */
  @Nullable
  default BugTrackReplayEvent process(@NotNull BugTrackReplayEvent event, @NotNull Hint hint) {
    return event;
  }

  /**
   * May mutate or drop a BugTrackLogEvent
   *
   * @param event the BugTrackLogEvent
   * @return the event itself, a mutated BugTrackLogEvent or null
   */
  @Nullable
  default BugTrackLogEvent process(@NotNull BugTrackLogEvent event) {
    return event;
  }

  /**
   * May mutate or drop a BugTrackMetricsEvent
   *
   * @param event the BugTrackMetricsEvent
   * @return the event itself, a mutated BugTrackMetricsEvent or null
   */
  @Nullable
  default BugTrackMetricsEvent process(@NotNull BugTrackMetricsEvent event, @NotNull Hint hint) {
    return event;
  }

  /**
   * Controls when this EventProcessor is invoked.
   *
   * @return order higher number = later, lower number = earlier (negative values may also be
   *     passed), null = latest (note: multiple event processors using null may lead to random
   *     ordering)
   */
  default @Nullable Long getOrder() {
    return null;
  }
}
