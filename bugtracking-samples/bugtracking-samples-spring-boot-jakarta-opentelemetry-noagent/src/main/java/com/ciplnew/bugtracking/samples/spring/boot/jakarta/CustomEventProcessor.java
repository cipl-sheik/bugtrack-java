package com.ciplnew.bugtracking.samples.spring.boot.jakarta;

import com.ciplnew.bugtracking.EventProcessor;
import com.ciplnew.bugtracking.Hint;
import com.ciplnew.bugtracking.BugTrackEvent;
import com.ciplnew.bugtracking.protocol.BugTrackRuntime;
import org.jetbrains.annotations.NotNull;
import org.springframework.boot.SpringBootVersion;
import org.springframework.stereotype.Component;

/**
 * Custom {@link EventProcessor} implementation lets modifying {@link BugTrackEvent}s before they are
 * sent to BugTrack.
 */
@Component
public class CustomEventProcessor implements EventProcessor {
  private final String springBootVersion;

  public CustomEventProcessor(String springBootVersion) {
    this.springBootVersion = springBootVersion;
  }

  public CustomEventProcessor() {
    this(SpringBootVersion.getVersion());
  }

  @Override
  public @NotNull BugTrackEvent process(@NotNull BugTrackEvent event, @NotNull Hint hint) {
    final BugTrackRuntime runtime = new BugTrackRuntime();
    runtime.setVersion(springBootVersion);
    runtime.setName("Spring Boot");
    event.getContexts().setRuntime(runtime);
    return event;
  }
}
