package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.protocol.Feedback;
import com.ciplnew.bugtracking.protocol.BugTrackId;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@ApiStatus.Internal
public final class NoOpFeedbackApi implements IFeedbackApi {

  private static final NoOpFeedbackApi instance = new NoOpFeedbackApi();

  private NoOpFeedbackApi() {}

  public static NoOpFeedbackApi getInstance() {
    return instance;
  }

  @Override
  public void show() {}

  @Override
  public void show(final @Nullable BugTrackFeedbackOptions.OptionsConfigurator configurator) {}

  @Override
  public void show(
      final @Nullable BugTrackId associatedEventId,
      final @Nullable BugTrackFeedbackOptions.OptionsConfigurator configurator) {}

  @Override
  public void enableOnShake() {}

  @Override
  public void disableOnShake() {}

  @Override
  public boolean isOnShakeEnabled() {
    return false;
  }

  @Override
  public @NotNull BugTrackId capture(final @NotNull Feedback feedback) {
    return BugTrackId.EMPTY_ID;
  }

  @Override
  public @NotNull BugTrackId capture(final @NotNull Feedback feedback, final @Nullable Hint hint) {
    return BugTrackId.EMPTY_ID;
  }

  @Override
  public @NotNull BugTrackId capture(
      final @NotNull Feedback feedback,
      final @Nullable Hint hint,
      final @Nullable ScopeCallback callback) {
    return BugTrackId.EMPTY_ID;
  }
}
