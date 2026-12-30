package com.ciplnew.bugtracking.android.core;

import android.content.Context;
import com.ciplnew.bugtracking.BugTrackFeedbackOptions;
import com.ciplnew.bugtracking.protocol.BugTrackId;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * @deprecated Use {@link BugTrackUserFeedbackForm} instead.
 */
@Deprecated
public final class BugTrackUserFeedbackDialog extends BugTrackUserFeedbackForm {

  BugTrackUserFeedbackDialog(
      final @NotNull Context context,
      final int themeResId,
      final @Nullable BugTrackId associatedEventId,
      final @Nullable BugTrackUserFeedbackForm.OptionsConfiguration configuration,
      final @Nullable BugTrackFeedbackOptions.OptionsConfigurator configurator) {
    super(context, themeResId, associatedEventId, configuration, configurator);
  }

  /**
   * @deprecated Use {@link BugTrackUserFeedbackForm.Builder} instead.
   */
  @Deprecated
  public static final class Builder extends BugTrackUserFeedbackForm.Builder {

    /**
     * Creates a builder for a {@link BugTrackUserFeedbackDialog} that uses the default alert dialog
     * theme.
     *
     * @param context the parent context
     * @deprecated Use {@link BugTrackUserFeedbackForm.Builder#Builder(Context)} instead.
     */
    @Deprecated
    public Builder(final @NotNull Context context) {
      super(context);
    }

    /**
     * Creates a builder for a {@link BugTrackUserFeedbackDialog} that uses an explicit theme
     * resource.
     *
     * @param context the parent context
     * @param themeResId the resource ID of the theme
     * @deprecated Use {@link BugTrackUserFeedbackForm.Builder#Builder(Context, int)} instead.
     */
    @Deprecated
    public Builder(Context context, int themeResId) {
      super(context, themeResId);
    }

    /**
     * Creates a builder for a {@link BugTrackUserFeedbackDialog} with a configuration.
     *
     * @param context the parent context
     * @param configuration the configuration for the feedback options
     * @deprecated Use {@link BugTrackUserFeedbackForm.Builder#Builder(Context,
     *     BugTrackUserFeedbackForm.OptionsConfiguration)} instead.
     */
    @Deprecated
    public Builder(
        final @NotNull Context context, final @Nullable OptionsConfiguration configuration) {
      super(context, configuration);
    }

    /**
     * Creates a builder for a {@link BugTrackUserFeedbackDialog} with a theme and configuration.
     *
     * @param context the parent context
     * @param themeResId the resource ID of the theme
     * @param configuration the configuration for the feedback options
     * @deprecated Use {@link BugTrackUserFeedbackForm.Builder#Builder(Context, int,
     *     BugTrackUserFeedbackForm.OptionsConfiguration)} instead.
     */
    @Deprecated
    public Builder(
        final @NotNull Context context,
        final int themeResId,
        final @Nullable OptionsConfiguration configuration) {
      super(context, themeResId, configuration);
    }

    @Deprecated
    @Override
    public Builder configurator(
        final @Nullable BugTrackFeedbackOptions.OptionsConfigurator configurator) {
      super.configurator(configurator);
      return this;
    }

    @Deprecated
    @Override
    public Builder associatedEventId(final @Nullable BugTrackId associatedEventId) {
      super.associatedEventId(associatedEventId);
      return this;
    }

    @Deprecated
    @Override
    public BugTrackUserFeedbackDialog create() {
      return new BugTrackUserFeedbackDialog(
          context, themeResId, associatedEventId, configuration, configurator);
    }
  }

  /**
   * @deprecated Use {@link BugTrackUserFeedbackForm.OptionsConfiguration} instead.
   */
  @Deprecated
  public interface OptionsConfiguration extends BugTrackUserFeedbackForm.OptionsConfiguration {}
}
