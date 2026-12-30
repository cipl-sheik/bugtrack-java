package com.ciplnew.bugtracking.logger;

import com.ciplnew.bugtracking.BugTrackLogEvent;
import org.jetbrains.annotations.NotNull;

public interface ILoggerBatchProcessor {
  void add(@NotNull BugTrackLogEvent event);

  void close(boolean isRestarting);

  /**
   * Flushes log events.
   *
   * @param timeoutMillis time in milliseconds
   */
  void flush(long timeoutMillis);
}
