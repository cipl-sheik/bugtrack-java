package com.ciplnew.bugtracking.android.core;

import android.util.Log;
import com.ciplnew.bugtracking.Breadcrumb;
import com.ciplnew.bugtracking.ScopesAdapter;
import com.ciplnew.bugtracking.BugTrack;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackLogLevel;
import com.ciplnew.bugtracking.logger.BugTrackLogParameters;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * This class replaces {@link android.util.Log} with its own implementations which creates a {@link
 * com.ciplnew.bugtracking.Breadcrumb} for each log. It only replaces log functions that meet a minimum level set
 * by the user on the BugTrack Android Gradle Plugin.
 */
@ApiStatus.Internal
public final class BugTrackLogcatAdapter {

  private static void addAsBreadcrumb(
      @Nullable String tag, @NotNull BugTrackLevel level, @Nullable String msg) {
    addAsBreadcrumb(tag, level, msg, null);
  }

  private static void addAsBreadcrumb(
      @Nullable String tag, @NotNull BugTrackLevel level, @Nullable Throwable tr) {
    addAsBreadcrumb(tag, level, null, tr);
  }

  private static void addAsBreadcrumb(
      @Nullable final String tag,
      @NotNull final BugTrackLevel level,
      @Nullable final String msg,
      @Nullable final Throwable tr) {
    Breadcrumb breadcrumb = new Breadcrumb();
    breadcrumb.setCategory("Logcat");
    breadcrumb.setMessage(msg);
    breadcrumb.setLevel(level);
    if (tag != null) {
      breadcrumb.setData("tag", tag);
    }
    if (tr != null && tr.getMessage() != null) {
      breadcrumb.setData("throwable", tr.getMessage());
    }
    BugTrack.addBreadcrumb(breadcrumb);
  }

  private static void addAsLog(
      @NotNull final BugTrackLogLevel level,
      @Nullable final String msg,
      @Nullable final Throwable tr) {
    final @NotNull ScopesAdapter scopes = ScopesAdapter.getInstance();
    // Check if logs are enabled before doing expensive operations
    if (!scopes.getOptions().getLogs().isEnabled()) {
      return;
    }
    final @Nullable String trMessage = tr != null ? tr.getMessage() : null;
    final @NotNull BugTrackLogParameters params = new BugTrackLogParameters();
    params.setOrigin("auto.log.logcat");

    if (tr == null || trMessage == null) {
      scopes.logger().log(level, params, msg);
    } else {
      scopes.logger().log(level, params, msg != null ? (msg + "\n" + trMessage) : trMessage);
    }
  }

  public static int v(@Nullable String tag, @Nullable String msg) {
    addAsBreadcrumb(tag, BugTrackLevel.DEBUG, msg);
    addAsLog(BugTrackLogLevel.TRACE, msg, null);
    return Log.v(tag, msg);
  }

  public static int v(@Nullable String tag, @Nullable String msg, @Nullable Throwable tr) {
    addAsBreadcrumb(tag, BugTrackLevel.DEBUG, msg, tr);
    addAsLog(BugTrackLogLevel.TRACE, msg, tr);
    return Log.v(tag, msg, tr);
  }

  public static int d(@Nullable String tag, @Nullable String msg) {
    addAsBreadcrumb(tag, BugTrackLevel.DEBUG, msg);
    addAsLog(BugTrackLogLevel.DEBUG, msg, null);
    return Log.d(tag, msg);
  }

  public static int d(@Nullable String tag, @Nullable String msg, @Nullable Throwable tr) {
    addAsBreadcrumb(tag, BugTrackLevel.DEBUG, msg, tr);
    addAsLog(BugTrackLogLevel.DEBUG, msg, tr);
    return Log.d(tag, msg, tr);
  }

  public static int i(@Nullable String tag, @Nullable String msg) {
    addAsBreadcrumb(tag, BugTrackLevel.INFO, msg);
    addAsLog(BugTrackLogLevel.INFO, msg, null);
    return Log.i(tag, msg);
  }

  public static int i(@Nullable String tag, @Nullable String msg, @Nullable Throwable tr) {
    addAsBreadcrumb(tag, BugTrackLevel.INFO, msg, tr);
    addAsLog(BugTrackLogLevel.INFO, msg, tr);
    return Log.i(tag, msg, tr);
  }

  public static int w(@Nullable String tag, @Nullable String msg) {
    addAsBreadcrumb(tag, BugTrackLevel.WARNING, msg);
    addAsLog(BugTrackLogLevel.WARN, msg, null);
    return Log.w(tag, msg);
  }

  public static int w(@Nullable String tag, @Nullable String msg, @Nullable Throwable tr) {
    addAsBreadcrumb(tag, BugTrackLevel.WARNING, msg, tr);
    addAsLog(BugTrackLogLevel.WARN, msg, tr);
    return Log.w(tag, msg, tr);
  }

  public static int w(@Nullable String tag, @Nullable Throwable tr) {
    addAsBreadcrumb(tag, BugTrackLevel.WARNING, tr);
    addAsLog(BugTrackLogLevel.WARN, null, tr);
    return Log.w(tag, tr);
  }

  public static int e(@Nullable String tag, @Nullable String msg) {
    addAsBreadcrumb(tag, BugTrackLevel.ERROR, msg);
    addAsLog(BugTrackLogLevel.ERROR, msg, null);
    return Log.e(tag, msg);
  }

  public static int e(@Nullable String tag, @Nullable String msg, @Nullable Throwable tr) {
    addAsBreadcrumb(tag, BugTrackLevel.ERROR, msg, tr);
    addAsLog(BugTrackLogLevel.ERROR, msg, tr);
    return Log.e(tag, msg, tr);
  }

  public static int wtf(@Nullable String tag, @Nullable String msg) {
    addAsBreadcrumb(tag, BugTrackLevel.ERROR, msg);
    addAsLog(BugTrackLogLevel.FATAL, msg, null);
    return Log.wtf(tag, msg);
  }

  public static int wtf(@Nullable String tag, @Nullable Throwable tr) {
    addAsBreadcrumb(tag, BugTrackLevel.ERROR, tr);
    addAsLog(BugTrackLogLevel.FATAL, null, tr);
    return Log.wtf(tag, tr);
  }

  public static int wtf(@Nullable String tag, @Nullable String msg, @Nullable Throwable tr) {
    addAsBreadcrumb(tag, BugTrackLevel.ERROR, msg, tr);
    addAsLog(BugTrackLogLevel.FATAL, msg, tr);
    return Log.wtf(tag, msg, tr);
  }
}
