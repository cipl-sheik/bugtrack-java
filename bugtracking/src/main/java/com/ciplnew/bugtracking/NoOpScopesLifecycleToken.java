package com.ciplnew.bugtracking;

import org.jetbrains.annotations.ApiStatus;

@ApiStatus.Internal
public final class NoOpScopesLifecycleToken implements IBugTrackLifecycleToken {

  private static final NoOpScopesLifecycleToken instance = new NoOpScopesLifecycleToken();

  private NoOpScopesLifecycleToken() {}

  public static NoOpScopesLifecycleToken getInstance() {
    return instance;
  }

  @Override
  public void close() {}
}
