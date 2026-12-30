package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.protocol.Feedback;
import com.ciplnew.bugtracking.protocol.BugTrackId;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

final class FeedbackApi implements IFeedbackApi {

  private final @NotNull IScopes scopes;

  FeedbackApi(final @NotNull IScopes scopes) {
    this.scopes = scopes;
  }

  @Override
  public void show() {
    show(null, null);
  }

  @Override
  public void show(final @Nullable BugTrackFeedbackOptions.OptionsConfigurator configurator) {
    show(null, configurator);
  }

  @Override
  public void show(
      final @Nullable BugTrackId associatedEventId,
      final @Nullable BugTrackFeedbackOptions.OptionsConfigurator configurator) {
    final @NotNull BugTrackOptions options = scopes.getOptions();
    options.getFeedbackOptions().getFormHandler().showForm(associatedEventId, configurator);
  }

  @Override
  public void enableOnShake() {
    scopes.getOptions().getFeedbackOptions().getShakeController().enableOnShake();
  }

  @Override
  public void disableOnShake() {
    scopes.getOptions().getFeedbackOptions().getShakeController().disableOnShake();
  }

  @Override
  public boolean isOnShakeEnabled() {
    return scopes.getOptions().getFeedbackOptions().getShakeController().isOnShakeEnabled();
  }

  @Override
  public @NotNull BugTrackId capture(final @NotNull Feedback feedback) {
    return scopes.captureFeedback(feedback);
  }

  @Override
  public @NotNull BugTrackId capture(final @NotNull Feedback feedback, final @Nullable Hint hint) {
    return scopes.captureFeedback(feedback, hint);
  }

  @Override
  public @NotNull BugTrackId capture(
      final @NotNull Feedback feedback,
      final @Nullable Hint hint,
      final @Nullable ScopeCallback callback) {
    return scopes.captureFeedback(feedback, hint, callback);
  }
}
