package com.ciplnew.bugtracking.clientreport;

import com.ciplnew.bugtracking.DataCategory;
import com.ciplnew.bugtracking.BugTrackEnvelope;
import com.ciplnew.bugtracking.BugTrackEnvelopeItem;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@ApiStatus.Internal
public interface IClientReportRecorder {
  void recordLostEnvelope(@NotNull DiscardReason reason, @Nullable BugTrackEnvelope envelope);

  void recordLostEnvelopeItem(
      @NotNull DiscardReason reason, @Nullable BugTrackEnvelopeItem envelopeItem);

  void recordLostEvent(@NotNull DiscardReason reason, @NotNull DataCategory category);

  void recordLostEvent(@NotNull DiscardReason reason, @NotNull DataCategory category, long count);

  @NotNull
  BugTrackEnvelope attachReportToEnvelope(@NotNull BugTrackEnvelope envelope);
}
