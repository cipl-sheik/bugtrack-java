package com.ciplnew.bugtracking.util.thread;

import com.ciplnew.bugtracking.protocol.BugTrackThread;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

@ApiStatus.Internal
public final class NoOpThreadChecker implements IThreadChecker {

  private static final NoOpThreadChecker instance = new NoOpThreadChecker();

  public static NoOpThreadChecker getInstance() {
    return instance;
  }

  @Override
  public boolean isMainThread(long threadId) {
    return false;
  }

  @Override
  public boolean isMainThread(@NotNull Thread thread) {
    return false;
  }

  @Override
  public boolean isMainThread() {
    return false;
  }

  @Override
  public boolean isMainThread(@NotNull BugTrackThread bugtrackThread) {
    return false;
  }

  @Override
  public @NotNull String getCurrentThreadName() {
    return "";
  }

  @Override
  public long currentThreadSystemId() {
    return 0;
  }
}
