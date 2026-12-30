package com.ciplnew.bugtracking.android.core;

import android.annotation.SuppressLint;
import android.app.Application;
import android.content.Context;
import android.os.Build;
import android.os.Process;
import android.os.SystemClock;
import android.os.Trace;
import com.ciplnew.bugtracking.ILogger;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.IBugTrackExecutorService;
import com.ciplnew.bugtracking.IBugTrackLifecycleToken;
import com.ciplnew.bugtracking.Integration;
import com.ciplnew.bugtracking.BugTrack;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.Session;
import com.ciplnew.bugtracking.android.core.internal.time.AndroidMonotonicTicker;
import com.ciplnew.bugtracking.android.core.performance.AppStartMetrics;
import com.ciplnew.bugtracking.android.core.performance.TimeSpan;
import com.ciplnew.bugtracking.android.fragment.FragmentLifecycleIntegration;
import com.ciplnew.bugtracking.android.timber.BugTrackTimberIntegration;
import com.ciplnew.bugtracking.internal.InternalServices;
import com.ciplnew.bugtracking.internal.LegacyOptionsBridge;
import com.ciplnew.bugtracking.time.Stopwatch;
import com.ciplnew.bugtracking.util.AutoClosableReentrantLock;
import com.ciplnew.bugtracking.util.FileUtils;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** BugTrack initialization class */
public final class BugTrackAndroid {

  // SystemClock.uptimeMillis() isn't affected by phone provider or clock changes.
  private static final long sdkInitMillis = SystemClock.uptimeMillis();

  // There are no options to take the ticker from at class load.
  private static final @NotNull Stopwatch sdkInitStopwatch =
      Stopwatch.started(AndroidMonotonicTicker.getInstance());

  static final String BUGTRACK_FRAGMENT_INTEGRATION_CLASS_NAME =
      "com.ciplnew.bugtracking.android.fragment.FragmentLifecycleIntegration";

  static final String BUGTRACK_TIMBER_INTEGRATION_CLASS_NAME =
      "com.ciplnew.bugtracking.android.timber.BugTrackTimberIntegration";

  static final String BUGTRACK_REPLAY_INTEGRATION_CLASS_NAME =
      "com.ciplnew.bugtracking.android.replay.ReplayIntegration";

  static final String BUGTRACK_DISTRIBUTION_INTEGRATION_CLASS_NAME =
      "com.ciplnew.bugtracking.android.distribution.DistributionIntegration";

  private static final String TIMBER_CLASS_NAME = "timber.log.Timber";
  private static final String FRAGMENT_CLASS_NAME =
      "androidx.fragment.app.FragmentManager$FragmentLifecycleCallbacks";

  // the process of BugTrackNdkCrashService in bugtrack-android-ndk-outproc
  private static final String NDK_CRASH_SERVICE_PROCESS_SUFFIX = ".bugtrack_ndk_crash";

  static final @NotNull AutoClosableReentrantLock staticLock = new AutoClosableReentrantLock();

  private BugTrackAndroid() {}

  /**
   * BugTrack initialization method if auto-init is disabled
   *
   * @param context Application. context
   */
  public static void init(@NotNull final Context context) {
    init(context, new AndroidLogger());
  }

  /**
   * BugTrack initialization with a custom logger
   *
   * @param context Application. context
   * @param logger your custom logger that implements ILogger
   */
  public static void init(@NotNull final Context context, @NotNull ILogger logger) {
    init(context, logger, options -> {});
  }

  /**
   * BugTrack initialization with a configuration handler that may override the default options
   *
   * @param context Application. context
   * @param configuration BugTrack.OptionsConfiguration configuration handler
   */
  public static void init(
      @NotNull final Context context,
      @NotNull BugTrack.OptionsConfiguration<BugTrackAndroidOptions> configuration) {
    init(context, new AndroidLogger(), configuration);
  }

  /**
   * BugTrack initialization with a configuration handler and custom logger
   *
   * @param context Application. context
   * @param logger your custom logger that implements ILogger
   * @param configuration BugTrack.OptionsConfiguration configuration handler
   */
  @SuppressLint("NewApi")
  public static void init(
      @NotNull final Context context,
      @NotNull ILogger logger,
      @NotNull BugTrack.OptionsConfiguration<BugTrackAndroidOptions> configuration) {
    if (isNdkCrashServiceProcess()) {
      logger.log(
          BugTrackLevel.DEBUG, "Skipping BugTrackAndroid.init in the NDK crash service process.");
      return;
    }

    // Started before acquiring the lock so it stays balanced with the endSection() in the finally
    // even if acquire() throws.
    Trace.beginSection("BugTrackAndroid.init");
    try (final @NotNull IBugTrackLifecycleToken ignored = staticLock.acquire()) {
      final @NotNull InternalServices.Builder services =
          InternalServices.builder().monotonicTicker(AndroidMonotonicTicker.getInstance());
      BugTrack.init(
          new BugTrackAndroidOptionsContainer(),
          options -> {
            final com.ciplnew.bugtracking.util.LoadClass classLoader = new com.ciplnew.bugtracking.util.LoadClass();
            final boolean isTimberUpstreamAvailable =
                classLoader.isClassAvailable(TIMBER_CLASS_NAME, options);
            final boolean isFragmentUpstreamAvailable =
                classLoader.isClassAvailable(FRAGMENT_CLASS_NAME, options);
            final boolean isFragmentAvailable =
                (isFragmentUpstreamAvailable
                    && classLoader.isClassAvailable(
                        BUGTRACK_FRAGMENT_INTEGRATION_CLASS_NAME, options));
            final boolean isTimberAvailable =
                (isTimberUpstreamAvailable
                    && classLoader.isClassAvailable(BUGTRACK_TIMBER_INTEGRATION_CLASS_NAME, options));
            final boolean isReplayAvailable =
                classLoader.isClassAvailable(BUGTRACK_REPLAY_INTEGRATION_CLASS_NAME, options);
            final boolean isDistributionAvailable =
                classLoader.isClassAvailable(BUGTRACK_DISTRIBUTION_INTEGRATION_CLASS_NAME, options);

            final BuildInfoProvider buildInfoProvider = new BuildInfoProvider(logger);
            final com.ciplnew.bugtracking.util.LoadClass loadClass = new com.ciplnew.bugtracking.util.LoadClass();
            final ActivityFramesTracker activityFramesTracker =
                new ActivityFramesTracker(loadClass, options);

            AndroidOptionsInitializer.loadDefaultAndMetadataOptions(
                options, context, logger, buildInfoProvider);

            // We install the default integrations before the option configuration, so that the user
            // can remove any of them. Integrations will not evaluate the options immediately, but
            // will use them later, after being configured.
            AndroidOptionsInitializer.installDefaultIntegrations(
                context,
                options,
                buildInfoProvider,
                loadClass,
                activityFramesTracker,
                isFragmentAvailable,
                isTimberAvailable,
                isReplayAvailable,
                isDistributionAvailable);

            try {
              configuration.configure(options);
            } catch (Throwable t) {
              // let it slip, but log it
              options
                  .getLogger()
                  .log(
                      BugTrackLevel.ERROR,
                      "Error in the 'OptionsConfiguration.configure' callback.",
                      t);
            }

            // if BugTrackPerformanceProvider was disabled or removed,
            // we set the app start / sdk init time here instead
            final @NotNull AppStartMetrics appStartMetrics = AppStartMetrics.getInstance();
            if (options.isEnablePerformanceV2()
                && buildInfoProvider.getSdkInfoVersion() >= android.os.Build.VERSION_CODES.N) {
              final @NotNull TimeSpan appStartTimeSpan = appStartMetrics.getAppStartTimeSpan();
              if (appStartTimeSpan.hasNotStarted()) {
                appStartTimeSpan.setStartedAt(Process.getStartUptimeMillis());
              }
            }
            if (context.getApplicationContext() instanceof Application) {
              appStartMetrics.registerLifecycleCallbacks(
                  (Application) context.getApplicationContext());
            }
            final @NotNull TimeSpan sdkInitTimeSpan = appStartMetrics.getSdkInitTimeSpan();
            if (sdkInitTimeSpan.hasNotStarted()) {
              sdkInitTimeSpan.setStartedAt(sdkInitMillis);
              appStartMetrics.setSdkInitStopwatch(sdkInitStopwatch);
            }

            // Created before the integrations and processors, which start using it right away.
            final @NotNull IBugTrackExecutorService executorService =
                LegacyOptionsBridge.executorOrNew(options);
            services.executorService(executorService);

            AndroidOptionsInitializer.initializeIntegrationsAndProcessors(
                options,
                executorService,
                context,
                buildInfoProvider,
                loadClass,
                activityFramesTracker,
                isReplayAvailable);

            deduplicateIntegrations(options, isFragmentAvailable, isTimberAvailable);
          },
          services,
          true);

      final @NotNull IScopes scopes = BugTrack.getCurrentScopes();
      if (ContextUtils.isForegroundImportance()) {
        if (scopes.getOptions().isEnableAutoSessionTracking()) {
          // The LifecycleWatcher of AppLifecycleIntegration may already started a session
          // so only start a session if it's not already started
          // This e.g. happens on React Native, or e.g. on deferred SDK init
          final AtomicBoolean sessionStarted = new AtomicBoolean(false);
          scopes.configureScope(scope -> {
            final @Nullable Session currentSession = scope.getSession();
            if (currentSession != null && currentSession.getStarted() != null) {
              sessionStarted.set(true);
            }
          });
          if (!sessionStarted.get()) {
            scopes.startSession();
          }
        }
        scopes.getOptions().getReplayController().onAppForegrounded(true);
      }
    } catch (IllegalAccessException e) {
      logger.log(BugTrackLevel.FATAL, "Fatal error during BugTrackAndroid.init(...)", e);

      // This is awful. Should we have this all on the interface and let the caller deal with these?
      // They mean bug in the SDK.
      throw new RuntimeException("Failed to initialize BugTrack's SDK", e);
    } catch (InstantiationException e) {
      logger.log(BugTrackLevel.FATAL, "Fatal error during BugTrackAndroid.init(...)", e);

      throw new RuntimeException("Failed to initialize BugTrack's SDK", e);
    } catch (NoSuchMethodException e) {
      logger.log(BugTrackLevel.FATAL, "Fatal error during BugTrackAndroid.init(...)", e);

      throw new RuntimeException("Failed to initialize BugTrack's SDK", e);
    } catch (InvocationTargetException e) {
      logger.log(BugTrackLevel.FATAL, "Fatal error during BugTrackAndroid.init(...)", e);

      throw new RuntimeException("Failed to initialize BugTrack's SDK", e);
    } finally {
      Trace.endSection();
    }
  }

  /**
   * Deduplicate potentially duplicated Fragment and Timber integrations, which can be added
   * automatically by our SDK as well as by the user. The user's ones (provided last in the
   * options.integrations list) win over ours.
   *
   * @param options BugTrackOptions to retrieve integrations from
   */
  private static void deduplicateIntegrations(
      final @NotNull BugTrackOptions options,
      final boolean isFragmentAvailable,
      final boolean isTimberAvailable) {

    final List<Integration> timberIntegrations = new ArrayList<>();
    final List<Integration> fragmentIntegrations = new ArrayList<>();
    final List<Integration> systemEventsIntegrations = new ArrayList<>();

    for (final Integration integration : options.getIntegrations()) {
      if (isFragmentAvailable) {
        if (integration instanceof FragmentLifecycleIntegration) {
          fragmentIntegrations.add(integration);
        }
      }
      if (isTimberAvailable) {
        if (integration instanceof BugTrackTimberIntegration) {
          timberIntegrations.add(integration);
        }
      }
      if (integration instanceof SystemEventsBreadcrumbsIntegration) {
        systemEventsIntegrations.add(integration);
      }
    }

    if (fragmentIntegrations.size() > 1) {
      for (int i = 0; i < fragmentIntegrations.size() - 1; i++) {
        final Integration integration = fragmentIntegrations.get(i);
        options.getIntegrations().remove(integration);
      }
    }

    if (timberIntegrations.size() > 1) {
      for (int i = 0; i < timberIntegrations.size() - 1; i++) {
        final Integration integration = timberIntegrations.get(i);
        options.getIntegrations().remove(integration);
      }
    }

    if (systemEventsIntegrations.size() > 1) {
      for (int i = 0; i < systemEventsIntegrations.size() - 1; i++) {
        final Integration integration = systemEventsIntegrations.get(i);
        options.getIntegrations().remove(integration);
      }
    }
  }

  @SuppressLint("NewApi")
  private static boolean isNdkCrashServiceProcess() {
    if (!new com.ciplnew.bugtracking.util.LoadClass()
        .isClassAvailable(NdkIntegration.BUGTRACK_NDK_OUTPROC_CLASS_NAME, (ILogger) null)) {
      return false;
    }
    final @Nullable String processName =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
            ? Application.getProcessName()
            : readProcessName();
    return processName != null && processName.endsWith(NDK_CRASH_SERVICE_PROCESS_SUFFIX);
  }

  // argv[0] of an app process is its process name
  private static @Nullable String readProcessName() {
    try {
      final @Nullable String cmdline = FileUtils.readText(new File("/proc/self/cmdline"));
      if (cmdline == null) {
        return null;
      }
      final int end = cmdline.indexOf('\0');
      return end >= 0 ? cmdline.substring(0, end) : cmdline;
    } catch (IOException e) {
      return null;
    }
  }
}
