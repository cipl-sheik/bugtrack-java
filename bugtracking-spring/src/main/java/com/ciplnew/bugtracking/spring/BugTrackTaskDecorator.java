package com.ciplnew.bugtracking.spring;

import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.IBugTrackLifecycleToken;
import com.ciplnew.bugtracking.BugTrack;
import java.util.concurrent.Callable;
import org.jetbrains.annotations.NotNull;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.Async;

/**
 * Forks scopes for the thread running a {@link Runnable} given by parameter. Used to propagate the
 * current {@link IScopes} on the thread executing async task - like MVC controller methods
 * returning a {@link Callable} or Spring beans methods annotated with {@link Async}.
 */
public final class BugTrackTaskDecorator implements TaskDecorator {
  @Override
  public @NotNull Runnable decorate(final @NotNull Runnable runnable) {
    final @NotNull IScopes forkedScopes =
        BugTrack.getCurrentScopes().forkedScopes("BugTrackTaskDecorator");

    return () -> {
      try (final @NotNull IBugTrackLifecycleToken ignored = forkedScopes.makeCurrent()) {
        runnable.run();
      }
    };
  }
}
