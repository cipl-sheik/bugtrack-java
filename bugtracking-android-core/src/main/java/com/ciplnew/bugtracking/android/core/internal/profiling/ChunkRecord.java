package com.ciplnew.bugtracking.android.core.internal.profiling;

import com.ciplnew.bugtracking.BugTrackDate;
import com.ciplnew.bugtracking.profiling.ProfileRecordingState;
import com.ciplnew.bugtracking.protocol.BugTrackId;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A profile chunk that was started, together with the outcome of its collection, so that spans
 * tagged with a profiler id can find out whether a profile covering them exists.
 *
 * <p>The profiler that produces the chunk writes the outcome from an OS binder thread or from the
 * executor thread, while the thread that finishes a transaction reads it. The recording state is
 * therefore guarded by the record's monitor, as two writers must not lose a reported failure
 * between them. The end timestamp only ever has one writer, so it is volatile.
 */
@ApiStatus.Internal
public final class ChunkRecord {

  private final @NotNull BugTrackId profilerId;
  private final @NotNull BugTrackDate startTimestamp;
  private volatile @Nullable BugTrackDate endTimestamp = null;
  private @NotNull ProfileRecordingState recordingState = ProfileRecordingState.UNKNOWN;

  public ChunkRecord(final @NotNull BugTrackId profilerId, final @NotNull BugTrackDate startTimestamp) {
    this.profilerId = profilerId;
    this.startTimestamp = startTimestamp;
  }

  /** Marks the end of the chunk. Its outcome is only known once the trace file is collected. */
  public void setEndTimestamp(final @NotNull BugTrackDate endTimestamp) {
    this.endTimestamp = endTimestamp;
  }

  public boolean hasEnded() {
    return endTimestamp != null;
  }

  /**
   * Marks the outcome of the chunk. {@link ProfileRecordingState#NOT_RECORDED} is final: once it is
   * known that no trace file exists, a result the OS delivers late cannot revive the chunk.
   */
  public synchronized void setRecordingState(final @NotNull ProfileRecordingState recordingState) {
    if (this.recordingState == ProfileRecordingState.NOT_RECORDED) {
      return;
    }
    this.recordingState = recordingState;
  }

  public synchronized @NotNull ProfileRecordingState getRecordingState() {
    return recordingState;
  }

  public @NotNull BugTrackId getProfilerId() {
    return profilerId;
  }

  public @NotNull BugTrackDate getStartTimestamp() {
    return startTimestamp;
  }

  /**
   * Tells whether the chunk covers any part of the given window.
   *
   * <p>Keep this in sync with the rules the backend uses to decide which chunks it shows for a
   * transaction, for as long as there is no protocol for a chunk that produced nothing.
   */
  public boolean overlaps(final @NotNull BugTrackDate startTime, final @NotNull BugTrackDate endTime) {
    if (endTime.isBefore(startTimestamp)) {
      return false;
    }
    // A chunk that is still running has no end yet, and covers everything from its start onward
    final @Nullable BugTrackDate endTimestamp = this.endTimestamp;
    return endTimestamp == null || !startTime.isAfter(endTimestamp);
  }
}
