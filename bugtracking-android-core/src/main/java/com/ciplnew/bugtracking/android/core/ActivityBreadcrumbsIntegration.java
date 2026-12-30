package com.ciplnew.bugtracking.android.core;

import static com.ciplnew.bugtracking.TypeCheckHint.ANDROID_ACTIVITY;
import static com.ciplnew.bugtracking.util.IntegrationUtils.addIntegrationToSdkVersion;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import com.ciplnew.bugtracking.Breadcrumb;
import com.ciplnew.bugtracking.Hint;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.IBugTrackLifecycleToken;
import com.ciplnew.bugtracking.Integration;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.util.AutoClosableReentrantLock;
import com.ciplnew.bugtracking.util.Objects;
import java.io.Closeable;
import java.io.IOException;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Automatically adds breadcrumbs for Activity Lifecycle Events. */
public final class ActivityBreadcrumbsIntegration
    implements Integration, Closeable, Application.ActivityLifecycleCallbacks {

  private final @NotNull Application application;
  private @Nullable IScopes scopes;
  private boolean enabled;
  private final @NotNull AutoClosableReentrantLock lock = new AutoClosableReentrantLock();

  // TODO check if locking is even required at all for lifecycle methods
  public ActivityBreadcrumbsIntegration(final @NotNull Application application) {
    this.application = Objects.requireNonNull(application, "Application is required");
  }

  @Override
  public void register(final @NotNull IScopes scopes, final @NotNull BugTrackOptions options) {
    final BugTrackAndroidOptions androidOptions =
        Objects.requireNonNull(
            (options instanceof BugTrackAndroidOptions) ? (BugTrackAndroidOptions) options : null,
            "BugTrackAndroidOptions is required");

    this.scopes = Objects.requireNonNull(scopes, "Scopes are required");
    this.enabled = androidOptions.isEnableActivityLifecycleBreadcrumbs();
    options
        .getLogger()
        .log(BugTrackLevel.DEBUG, "ActivityBreadcrumbsIntegration enabled: %s", enabled);

    if (enabled) {
      application.registerActivityLifecycleCallbacks(this);
      options.getLogger().log(BugTrackLevel.DEBUG, "ActivityBreadcrumbIntegration installed.");
      addIntegrationToSdkVersion("ActivityBreadcrumbs");
    }
  }

  @Override
  public void close() throws IOException {
    if (enabled) {
      application.unregisterActivityLifecycleCallbacks(this);
      if (scopes != null) {
        scopes
            .getOptions()
            .getLogger()
            .log(BugTrackLevel.DEBUG, "ActivityBreadcrumbsIntegration removed.");
      }
    }
  }

  @Override
  public void onActivityCreated(
      final @NotNull Activity activity, final @Nullable Bundle savedInstanceState) {
    try (final @NotNull IBugTrackLifecycleToken ignored = lock.acquire()) {
      addBreadcrumb(activity, "created");
    }
  }

  @Override
  public void onActivityStarted(final @NotNull Activity activity) {
    try (final @NotNull IBugTrackLifecycleToken ignored = lock.acquire()) {
      addBreadcrumb(activity, "started");
    }
  }

  @Override
  public void onActivityResumed(final @NotNull Activity activity) {
    try (final @NotNull IBugTrackLifecycleToken ignored = lock.acquire()) {
      addBreadcrumb(activity, "resumed");
    }
  }

  @Override
  public void onActivityPaused(final @NotNull Activity activity) {
    try (final @NotNull IBugTrackLifecycleToken ignored = lock.acquire()) {
      addBreadcrumb(activity, "paused");
    }
  }

  @Override
  public void onActivityStopped(final @NotNull Activity activity) {
    try (final @NotNull IBugTrackLifecycleToken ignored = lock.acquire()) {
      addBreadcrumb(activity, "stopped");
    }
  }

  @Override
  public void onActivitySaveInstanceState(
      final @NotNull Activity activity, final @NotNull Bundle outState) {
    try (final @NotNull IBugTrackLifecycleToken ignored = lock.acquire()) {
      addBreadcrumb(activity, "saveInstanceState");
    }
  }

  @Override
  public void onActivityDestroyed(final @NotNull Activity activity) {
    try (final @NotNull IBugTrackLifecycleToken ignored = lock.acquire()) {
      addBreadcrumb(activity, "destroyed");
    }
  }

  private void addBreadcrumb(final @NotNull Activity activity, final @NotNull String state) {
    if (scopes == null) {
      return;
    }

    final Breadcrumb breadcrumb = new Breadcrumb();
    breadcrumb.setType("navigation");
    breadcrumb.setData("state", state);
    breadcrumb.setData("screen", getActivityName(activity));
    breadcrumb.setCategory("ui.lifecycle");
    breadcrumb.setLevel(BugTrackLevel.INFO);

    final Hint hint = new Hint();
    hint.set(ANDROID_ACTIVITY, activity);

    scopes.addBreadcrumb(breadcrumb, hint);
  }

  private @NotNull String getActivityName(final @NotNull Activity activity) {
    return activity.getClass().getSimpleName();
  }
}
