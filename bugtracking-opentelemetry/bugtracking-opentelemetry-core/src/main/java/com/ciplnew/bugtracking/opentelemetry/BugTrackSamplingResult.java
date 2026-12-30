package com.ciplnew.bugtracking.opentelemetry;

import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.sdk.trace.samplers.SamplingDecision;
import io.opentelemetry.sdk.trace.samplers.SamplingResult;
import com.ciplnew.bugtracking.TracesSamplingDecision;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

@ApiStatus.Internal
public final class BugTrackSamplingResult implements SamplingResult {
  private final TracesSamplingDecision bugtrackingDecision;

  public BugTrackSamplingResult(final @NotNull TracesSamplingDecision bugtrackingDecision) {
    this.bugtrackingDecision = bugtrackingDecision;
  }

  @Override
  public SamplingDecision getDecision() {
    if (bugtrackingDecision.getSampled()) {
      return SamplingDecision.RECORD_AND_SAMPLE;
    } else {
      return SamplingDecision.RECORD_ONLY;
    }
  }

  @Override
  public Attributes getAttributes() {
    return Attributes.builder()
        .put(InternalSemanticAttributes.SAMPLED, bugtrackingDecision.getSampled())
        .put(InternalSemanticAttributes.SAMPLE_RATE, bugtrackingDecision.getSampleRate())
        .put(InternalSemanticAttributes.SAMPLE_RAND, bugtrackingDecision.getSampleRand())
        .put(InternalSemanticAttributes.PROFILE_SAMPLED, bugtrackingDecision.getProfileSampled())
        .put(InternalSemanticAttributes.PROFILE_SAMPLE_RATE, bugtrackingDecision.getProfileSampleRate())
        .build();
  }

  public TracesSamplingDecision getBugTrackDecision() {
    return bugtrackingDecision;
  }
}
