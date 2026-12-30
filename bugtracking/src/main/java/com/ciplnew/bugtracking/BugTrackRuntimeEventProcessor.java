package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.internal.eventprocessor.BugTrackEventProcessor;
import com.ciplnew.bugtracking.protocol.BugTrackRuntime;
import com.ciplnew.bugtracking.protocol.BugTrackTransaction;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Attaches Java vendor and version to events and transactions. */
final class BugTrackRuntimeEventProcessor implements BugTrackEventProcessor {
  private final @Nullable String javaVersion;
  private final @Nullable String javaVendor;

  public BugTrackRuntimeEventProcessor(
      final @Nullable String javaVersion, final @Nullable String javaVendor) {
    this.javaVersion = javaVersion;
    this.javaVendor = javaVendor;
  }

  public BugTrackRuntimeEventProcessor() {
    this(System.getProperty("java.version"), System.getProperty("java.vendor"));
  }

  @Override
  public @NotNull BugTrackEvent process(final @NotNull BugTrackEvent event, final @Nullable Hint hint) {
    return process(event);
  }

  @Override
  public @NotNull BugTrackTransaction process(
      final @NotNull BugTrackTransaction transaction, final @Nullable Hint hint) {
    return process(transaction);
  }

  private <T extends BugTrackBaseEvent> @NotNull T process(final @NotNull T event) {
    if (event.getContexts().getRuntime() == null) {
      event.getContexts().setRuntime(new BugTrackRuntime());
    }
    final BugTrackRuntime runtime = event.getContexts().getRuntime();
    if (runtime != null && runtime.getName() == null && runtime.getVersion() == null) {
      runtime.setName(javaVendor);
      runtime.setVersion(javaVersion);
    }
    return event;
  }

  @Override
  public @Nullable Long getOrder() {
    return 2000L;
  }
}
