package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.hints.AbnormalExit;
import com.ciplnew.bugtracking.hints.Cached;
import com.ciplnew.bugtracking.internal.eventprocessor.BugTrackEventProcessor;
import com.ciplnew.bugtracking.protocol.DebugMeta;
import com.ciplnew.bugtracking.protocol.SdkVersion;
import com.ciplnew.bugtracking.protocol.BugTrackException;
import com.ciplnew.bugtracking.protocol.BugTrackTransaction;
import com.ciplnew.bugtracking.protocol.User;
import com.ciplnew.bugtracking.util.HintUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@ApiStatus.Internal
public final class MainEventProcessor implements BugTrackEventProcessor {

  private final @NotNull BugTrackOptions options;
  private final @NotNull BugTrackThreadFactory bugtrackThreadFactory;
  private final @NotNull BugTrackExceptionFactory bugtrackExceptionFactory;

  public MainEventProcessor(final @NotNull BugTrackOptions options) {
    this.options = options;

    final BugTrackStackTraceFactory bugtrackStackTraceFactory =
        new BugTrackStackTraceFactory(this.options);

    bugtrackExceptionFactory = new BugTrackExceptionFactory(bugtrackStackTraceFactory);
    bugtrackThreadFactory = new BugTrackThreadFactory(bugtrackStackTraceFactory);
  }

  @Override
  public @NotNull BugTrackEvent process(final @NotNull BugTrackEvent event, final @NotNull Hint hint) {
    setCommons(event);
    setExceptions(event);
    setDebugMeta(event);
    setModules(event);

    if (shouldApplyScopeData(event, hint)) {
      processNonCachedEvent(event);
      setThreads(event, hint);
    }

    return event;
  }

  private void setDebugMeta(final @NotNull BugTrackBaseEvent event) {
    final DebugMeta debugMeta = DebugMeta.buildDebugMeta(event.getDebugMeta(), options);
    if (debugMeta != null) {
      event.setDebugMeta(debugMeta);
    }
  }

  private void setModules(final @NotNull BugTrackEvent event) {
    final Map<String, String> modules = options.getModulesLoader().getOrLoadModules();
    if (modules == null) {
      return;
    }

    final Map<String, String> eventModules = event.getModules();
    if (eventModules == null) {
      event.setModules(modules);
    } else {
      eventModules.putAll(modules);
    }
  }

  private boolean shouldApplyScopeData(
      final @NotNull BugTrackBaseEvent event, final @NotNull Hint hint) {
    if (HintUtils.shouldApplyScopeData(hint)) {
      return true;
    } else {
      options
          .getLogger()
          .log(
              BugTrackLevel.DEBUG,
              "Event was cached so not applying data relevant to the current app execution/version: %s",
              event.getEventId());
      return false;
    }
  }

  private void processNonCachedEvent(final @NotNull BugTrackBaseEvent event) {
    setRelease(event);
    setEnvironment(event);
    setServerName(event);
    setDist(event);
    setSdk(event);
    setTags(event);
    mergeUser(event);
  }

  @Override
  public @NotNull BugTrackTransaction process(
      final @NotNull BugTrackTransaction transaction, final @NotNull Hint hint) {
    setCommons(transaction);
    setDebugMeta(transaction);

    if (shouldApplyScopeData(transaction, hint)) {
      processNonCachedEvent(transaction);
    }

    return transaction;
  }

  @Override
  public @NotNull BugTrackReplayEvent process(
      final @NotNull BugTrackReplayEvent event, final @NotNull Hint hint) {
    setCommons(event);
    // TODO: maybe later it's needed to deobfuscate something (e.g. view hierarchy), for now the
    // TODO: protocol does not support it
    // setDebugMeta(event);

    if (shouldApplyScopeData(event, hint)) {
      processNonCachedEvent(event);
      final @Nullable SdkVersion replaySdkVersion = options.getSessionReplay().getSdkVersion();
      if (replaySdkVersion != null) {
        // we override the SdkVersion only for replay events as those may come from Hybrid SDKs
        event.setSdk(replaySdkVersion);
      }
    }
    return event;
  }

  @Override
  public @Nullable BugTrackLogEvent process(@NotNull BugTrackLogEvent event) {
    return event;
  }

  private void setCommons(final @NotNull BugTrackBaseEvent event) {
    setPlatform(event);
  }

  private void setPlatform(final @NotNull BugTrackBaseEvent event) {
    if (event.getPlatform() == null) {
      // this actually means JVM related.
      event.setPlatform(BugTrackBaseEvent.DEFAULT_PLATFORM);
    }
  }

  private void setRelease(final @NotNull BugTrackBaseEvent event) {
    if (event.getRelease() == null) {
      event.setRelease(options.getRelease());
    }
  }

  private void setEnvironment(final @NotNull BugTrackBaseEvent event) {
    if (event.getEnvironment() == null) {
      event.setEnvironment(options.getEnvironment());
    }
  }

  private void setServerName(final @NotNull BugTrackBaseEvent event) {
    if (event.getServerName() == null) {
      event.setServerName(options.getServerName());
    }

    if (options.isAttachServerName() && event.getServerName() == null) {
      event.setServerName(options.getHostnameCache().getHostname());
    }
  }

  private void setDist(final @NotNull BugTrackBaseEvent event) {
    if (event.getDist() == null) {
      event.setDist(options.getDist());
    }
  }

  private void setSdk(final @NotNull BugTrackBaseEvent event) {
    if (event.getSdk() == null) {
      event.setSdk(options.getSdkVersion());
    }
  }

  private void setTags(final @NotNull BugTrackBaseEvent event) {
    if (event.getTags() == null) {
      event.setTags(options.getTags());
    } else {
      for (Map.Entry<String, String> item : options.getTags().entrySet()) {
        if (!event.getTags().containsKey(item.getKey())) {
          event.setTag(item.getKey(), item.getValue());
        }
      }
    }
  }

  private void mergeUser(final @NotNull BugTrackBaseEvent event) {
    @Nullable User user = event.getUser();
    if (user == null) {
      user = new User();
      event.setUser(user);
    }
    if (user.getIpAddress() == null && options.getDataCollectionResolver().isUserInfo()) {
      user.setIpAddress(IpAddressUtils.DEFAULT_IP_ADDRESS);
    }
  }

  private void setExceptions(final @NotNull BugTrackEvent event) {
    final Throwable throwable = event.getThrowableMechanism();
    if (throwable != null) {
      event.setExceptions(bugtrackExceptionFactory.getBugTrackExceptions(throwable));
    }
  }

  private void setThreads(final @NotNull BugTrackEvent event, final @NotNull Hint hint) {
    if (event.getThreads() == null) {
      // collecting threadIds that came from the exception mechanism, so we can mark threads as
      // crashed properly
      List<Long> mechanismThreadIds = null;

      final List<BugTrackException> eventExceptions = event.getExceptions();

      if (eventExceptions != null && !eventExceptions.isEmpty()) {
        for (final BugTrackException item : eventExceptions) {
          if (item.getMechanism() != null && item.getThreadId() != null) {
            if (mechanismThreadIds == null) {
              mechanismThreadIds = new ArrayList<>();
            }
            mechanismThreadIds.add(item.getThreadId());
          }
        }
      }

      // typically Abnormal exits can be tackled by looking at the thread dump (e.g. ANRs), hence
      // we force attach threads regardless of the config
      if (options.isAttachThreads() || HintUtils.hasType(hint, AbnormalExit.class)) {
        final Object bugtrackSdkHint = HintUtils.getBugTrackSdkHint(hint);
        boolean ignoreCurrentThread = false;
        boolean attachStacktrace = options.isAttachStacktrace();
        if (bugtrackSdkHint instanceof AbnormalExit) {
          ignoreCurrentThread = ((AbnormalExit) bugtrackSdkHint).ignoreCurrentThread();
          attachStacktrace = true;
        }
        event.setThreads(
            bugtrackThreadFactory.getCurrentThreads(
                mechanismThreadIds, ignoreCurrentThread, attachStacktrace));
      } else if (options.isAttachStacktrace()
          && (eventExceptions == null || eventExceptions.isEmpty())
          && !isCachedHint(hint)) {
        // when attachStacktrace is enabled, we attach only the current thread and its stack traces,
        // if there are no exceptions, exceptions have its own stack traces.
        event.setThreads(bugtrackThreadFactory.getCurrentThread(options.isAttachStacktrace()));
      }
    }
  }

  /**
   * If the event has a Cached Hint, it means that it came from the EnvelopeFileObserver. We don't
   * want to append the current thread to the event.
   *
   * @param hint the Hints
   * @return true if Cached or false otherwise
   */
  private boolean isCachedHint(final @NotNull Hint hint) {
    return HintUtils.hasType(hint, Cached.class);
  }

  @Override
  public @Nullable Long getOrder() {
    return 0L;
  }
}
