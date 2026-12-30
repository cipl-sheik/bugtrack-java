package com.ciplnew.bugtracking.android.ndk.outproc;

import android.annotation.SuppressLint;
import android.content.Context;
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage;
import com.ciplnew.bugtracking.android.core.NdkHandlerStrategy;
import com.ciplnew.bugtracking.android.core.BugTrackAndroidOptions;
import com.ciplnew.bugtracking.android.ndk.DebugImagesLoader;
import com.ciplnew.bugtracking.android.ndk.NdkScopeObserver;
import com.ciplnew.bugtracking.internal.LegacyOptionsBridge;
import com.ciplnew.bugtracking.ndk.NativeModuleListLoader;
import com.ciplnew.bugtracking.ndk.NdkOptions;
import com.ciplnew.bugtracking.protocol.SdkVersion;
import com.ciplnew.bugtracking.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@ApiStatus.Internal
public final class BugTrackNdkOutproc {

  private static final @NotNull String PACKAGE_NAME = "maven:io.github.cipl-sheik:bugtracking-android-ndk-outproc";

  private static final @NotNull CountDownLatch loadLibraryLatch = new CountDownLatch(1);

  @SuppressLint("StaticFieldLeak") // the application context from NdkIntegration
  private static @Nullable Context serviceContext;

  private static @Nullable BugTrackNdkCrashService.Connection serviceConnection;

  private BugTrackNdkOutproc() {}

  static {
    new Thread(
            () -> {
              try {
                //noinspection UnstableApiUsage
                com.ciplnew.bugtracking.ndk.BugTrackNdk.loadNativeLibraries();
              } catch (UnsatisfiedLinkError e) {
                // ignored
                // if loadLibrary() fails, the later init() will throw an exception anyway
              } finally {
                loadLibraryLatch.countDown();
              }
            },
            "BugTrackNdkLoadLibs")
        .start();
  }

  /**
   * Init the NDK integration
   *
   * @param options the BugTrackAndroidOptions
   */
  public static void init(@NotNull final BugTrackAndroidOptions options) {
    init(null, options);
  }

  /**
   * Init the NDK integration
   *
   * @param context the Android context
   * @param options the BugTrackAndroidOptions
   */
  public static void init(
      @Nullable final Context context, @NotNull final BugTrackAndroidOptions options) {
    // no fork/exec fallback, the native crash daemon only runs in the crash service
    if (context == null) {
      throw new IllegalStateException("The NDK crash service needs a context");
    }

    addPackage(options.getSdkVersion());
    try {
      if (loadLibraryLatch.await(2000, TimeUnit.MILLISECONDS)) {
        final @NotNull NdkOptions ndkOptions =
            new NdkOptions(
                Objects.requireNonNull(options.getDsn(), "DSN is required for bugtracking-ndk"),
                options.isDebug(),
                Objects.requireNonNull(
                    options.getOutboxPath(), "outbox path is required for bugtracking-ndk"),
                options.getRelease(),
                options.getEnvironment(),
                options.getDist(),
                options.getMaxBreadcrumbs(),
                options.getNativeSdkName());

        final int handlerStrategy = options.getNdkHandlerStrategy();
        if (handlerStrategy == NdkHandlerStrategy.BUGTRACK_HANDLER_STRATEGY_DEFAULT.getValue()) {
          ndkOptions.setNdkHandlerStrategy(
              com.ciplnew.bugtracking.ndk.NdkHandlerStrategy.BUGTRACK_HANDLER_STRATEGY_DEFAULT);
        } else if (handlerStrategy
            == NdkHandlerStrategy.BUGTRACK_HANDLER_STRATEGY_CHAIN_AT_START.getValue()) {
          ndkOptions.setNdkHandlerStrategy(
              com.ciplnew.bugtracking.ndk.NdkHandlerStrategy.BUGTRACK_HANDLER_STRATEGY_CHAIN_AT_START);
        }

        final @Nullable Double tracesSampleRate = options.getTracesSampleRate();
        if (tracesSampleRate == null) {
          ndkOptions.setTracesSampleRate(0.0f);
        } else {
          ndkOptions.setTracesSampleRate(tracesSampleRate.floatValue());
        }

        ndkOptions.setEnableAppHangTracking(options.isEnableNdkAppHangTracking());
        ndkOptions.setAppHangTimeoutMillis(options.getNdkAppHangTimeoutIntervalMillis());

        final @Nullable BugTrackNdkCrashService.Connection connection =
            BugTrackNdkCrashService.start(context, options);
        if (connection == null) {
          throw new IllegalStateException("Failed to start the NDK crash service");
        }
        serviceContext = context;
        serviceConnection = connection;

        boolean initialized = false;
        try {
          //noinspection UnstableApiUsage
          com.ciplnew.bugtracking.ndk.BugTrackNdk.init(ndkOptions);
          initialized = true;
        } finally {
          if (!initialized) {
            unbindCrashService();
          }
        }

        // only add scope sync observer if the scope sync is enabled.
        if (options.isEnableScopeSync()) {
          // Called by reflection with only the options, so the internal services don't reach it.
          options.addScopeObserver(
              new NdkScopeObserver(options, LegacyOptionsBridge.executorOf(options)));
        }

        options.setDebugImagesLoader(new DebugImagesLoader(options, new NativeModuleListLoader()));
      } else {
        throw new IllegalStateException("Timeout waiting for BugTrack NDK library to load");
      }
    } catch (InterruptedException e) {
      throw new IllegalStateException(
          "Thread interrupted while waiting for NDK libs to be loaded", e);
    }
  }

  /** Closes the NDK integration */
  public static void close() {
    try {
      if (loadLibraryLatch.await(2000, TimeUnit.MILLISECONDS)) {
        //noinspection UnstableApiUsage
        com.ciplnew.bugtracking.ndk.BugTrackNdk.close();
      } else {
        throw new IllegalStateException("Timeout waiting for BugTrack NDK library to load");
      }
    } catch (InterruptedException e) {
      throw new IllegalStateException(
          "Thread interrupted while waiting for NDK libs to be loaded", e);
    } finally {
      unbindCrashService();
    }
  }

  private static void addPackage(final @Nullable SdkVersion sdkVersion) {
    BugTrackIntegrationPackageStorage.getInstance()
        .addPackage(PACKAGE_NAME, BuildConfig.VERSION_NAME);
    if (sdkVersion != null) {
      sdkVersion.addPackage(PACKAGE_NAME, BuildConfig.VERSION_NAME);
    }
  }

  private static void unbindCrashService() {
    final @Nullable Context context = serviceContext;
    final @Nullable BugTrackNdkCrashService.Connection connection = serviceConnection;
    serviceContext = null;
    serviceConnection = null;
    if (context != null && connection != null) {
      try {
        context.unbindService(connection);
      } finally {
        connection.close();
      }
    }
  }
}
