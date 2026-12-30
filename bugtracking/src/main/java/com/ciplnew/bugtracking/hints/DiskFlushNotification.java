package com.ciplnew.bugtracking.hints;

import com.ciplnew.bugtracking.protocol.BugTrackId;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface DiskFlushNotification {
  void markFlushed();

  boolean isFlushable(@Nullable BugTrackId eventId);

  void setFlushable(@NotNull BugTrackId eventId);
}
