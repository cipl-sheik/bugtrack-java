package com.ciplnew.bugtracking.android.core;

import static com.ciplnew.bugtracking.util.IntegrationUtils.addIntegrationToSdkVersion;

import android.content.Context;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.Integration;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.util.Objects;
import java.io.Closeable;
import java.io.IOException;
import java.lang.reflect.Method;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.TestOnly;

/** Enables the NDK error reporting for Android */
public final class NdkIntegration implements Integration, Closeable {

  public static final String BUGTRACK_NDK_CLASS_NAME = "com.ciplnew.bugtracking.android.ndk.BugTrackNdk";

  public static final String BUGTRACK_NDK_OUTPROC_CLASS_NAME =
      "com.ciplnew.bugtracking.android.ndk.outproc.BugTrackNdkOutproc";

  private final @Nullable Context context;
  private final @Nullable Class<?> bugtrackNdkClass;

  private @Nullable BugTrackAndroidOptions options;

  public NdkIntegration(final @Nullable Class<?> bugtrackNdkClass) {
    this(null, bugtrackNdkClass);
  }

  NdkIntegration(final @Nullable Context context, final @Nullable Class<?> bugtrackNdkClass) {
    this.context = context != null ? ContextUtils.getApplicationContext(context) : null;
    this.bugtrackNdkClass = bugtrackNdkClass;
  }

  @Override
  public final void register(final @NotNull IScopes scopes, final @NotNull BugTrackOptions options) {
    Objects.requireNonNull(scopes, "Scopes are required");
    this.options =
        Objects.requireNonNull(
            (options instanceof BugTrackAndroidOptions) ? (BugTrackAndroidOptions) options : null,
            "BugTrackAndroidOptions is required");

    final boolean enabled = this.options.isEnableNdk();
    this.options.getLogger().log(BugTrackLevel.DEBUG, "NdkIntegration enabled: %s", enabled);

    // Note: `scopes` isn't used here because the NDK integration writes files to disk which are
    // picked
    // up by another integration (EnvelopeFileObserverIntegration).
    if (enabled && bugtrackNdkClass != null) {
      final String cachedDir = this.options.getCacheDirPath();
      if (cachedDir == null) {
        this.options.getLogger().log(BugTrackLevel.ERROR, "No cache dir path is defined in options.");
        disableNdkIntegration(this.options);
        return;
      }

      try {
        Method method = null;
        Object[] args = null;
        if (context != null) {
          try {
            method = bugtrackNdkClass.getMethod("init", Context.class, BugTrackAndroidOptions.class);
            args = new Object[] {context, this.options};
          } catch (NoSuchMethodException e) {
            // an older bugtrack-android-ndk
            this.options
                .getLogger()
                .log(
                    BugTrackLevel.WARNING,
                    "BugTrackNdk.init(Context, BugTrackAndroidOptions) not found, using BugTrackNdk.init(BugTrackAndroidOptions).");
          }
        }
        if (method == null) {
          method = bugtrackNdkClass.getMethod("init", BugTrackAndroidOptions.class);
          args = new Object[] {this.options};
        }
        method.invoke(null, args);

        this.options.getLogger().log(BugTrackLevel.DEBUG, "NdkIntegration installed.");
        addIntegrationToSdkVersion("Ndk");
      } catch (NoSuchMethodException e) {
        disableNdkIntegration(this.options);
        this.options
            .getLogger()
            .log(BugTrackLevel.ERROR, "Failed to invoke the BugTrackNdk.init method.", e);
      } catch (Throwable e) {
        disableNdkIntegration(this.options);
        this.options.getLogger().log(BugTrackLevel.ERROR, "Failed to initialize BugTrackNdk.", e);
      }
    } else {
      disableNdkIntegration(this.options);
    }
  }

  private void disableNdkIntegration(final @NotNull BugTrackAndroidOptions options) {
    options.setEnableNdk(false);
    options.setEnableScopeSync(false);
  }

  @TestOnly
  @Nullable
  Class<?> getBugTrackNdkClass() {
    return bugtrackNdkClass;
  }

  @Override
  public void close() throws IOException {
    if (options != null && options.isEnableNdk() && bugtrackNdkClass != null) {
      try {
        final Method method = bugtrackNdkClass.getMethod("close");
        method.invoke(null, new Object[0]);

        options.getLogger().log(BugTrackLevel.DEBUG, "NdkIntegration removed.");
      } catch (NoSuchMethodException e) {
        options
            .getLogger()
            .log(BugTrackLevel.ERROR, "Failed to invoke the BugTrackNdk.close method.", e);
      } catch (Throwable e) {
        options.getLogger().log(BugTrackLevel.ERROR, "Failed to close BugTrackNdk.", e);
      } finally {
        disableNdkIntegration(this.options);
      }
    }
  }
}
