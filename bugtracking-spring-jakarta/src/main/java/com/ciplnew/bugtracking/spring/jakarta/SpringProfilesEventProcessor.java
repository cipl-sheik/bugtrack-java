package com.ciplnew.bugtracking.spring.jakarta;

import com.ciplnew.bugtracking.Hint;
import com.ciplnew.bugtracking.BugTrackBaseEvent;
import com.ciplnew.bugtracking.BugTrackEvent;
import com.ciplnew.bugtracking.BugTrackReplayEvent;
import com.ciplnew.bugtracking.internal.eventprocessor.BugTrackEventProcessor;
import com.ciplnew.bugtracking.protocol.BugTrackTransaction;
import com.ciplnew.bugtracking.protocol.Spring;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.springframework.core.env.Environment;

/**
 * Attaches the list of active Spring profiles (an empty list if only the default profile is active)
 * to the {@link com.ciplnew.bugtracking.TraceContext} associated with the event.
 */
public final class SpringProfilesEventProcessor implements BugTrackEventProcessor {
  private final @NotNull Environment environment;

  @Override
  public @NotNull BugTrackEvent process(final @NotNull BugTrackEvent event, final @NotNull Hint hint) {
    processInternal(event);
    return event;
  }

  @Override
  public @NotNull BugTrackTransaction process(
      final @NotNull BugTrackTransaction transaction, final @NotNull Hint hint) {
    processInternal(transaction);
    return transaction;
  }

  @Override
  public @NotNull BugTrackReplayEvent process(
      final @NotNull BugTrackReplayEvent event, final @NotNull Hint hint) {
    processInternal(event);
    return event;
  }

  private void processInternal(final @NotNull BugTrackBaseEvent event) {
    @Nullable String[] activeProfiles = environment.getActiveProfiles();
    @NotNull Spring springContext = new Spring();
    springContext.setActiveProfiles(activeProfiles);
    event.getContexts().setSpring(springContext);
  }

  public SpringProfilesEventProcessor(final @NotNull Environment environment) {
    this.environment = environment;
  }
}
