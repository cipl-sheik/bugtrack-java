package com.ciplnew.bugtracking.clientreport;

import com.ciplnew.bugtracking.DataCategory;
import com.ciplnew.bugtracking.BugTrackEnvelope;
import com.ciplnew.bugtracking.BugTrackEnvelopeItem;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@ApiStatus.Internal
public final class NoOpClientReportRecorder implements IClientReportRecorder {
  @Override
  public void recordLostEnvelope(@NotNull DiscardReason reason, @Nullable BugTrackEnvelope envelope) {
    // do nothing
  }

  @Override
  public void recordLostEnvelopeItem(
      @NotNull DiscardReason reason, @Nullable BugTrackEnvelopeItem envelopeItem) {
    // do nothing
  }

  @Override
  public void recordLostEvent(@NotNull DiscardReason reason, @NotNull DataCategory category) {
    // do nothing
  }

  @Override
  public void recordLostEvent(
      @NotNull DiscardReason reason, @NotNull DataCategory category, long count) {
    // do nothing
  }

  @Override
  public @NotNull BugTrackEnvelope attachReportToEnvelope(@NotNull BugTrackEnvelope envelope) {
    return envelope;
  }
}
