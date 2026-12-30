package com.ciplnew.bugtracking;

import org.jetbrains.annotations.ApiStatus;

@ApiStatus.Internal
public final class BugTrackInstantDateProvider implements BugTrackDateProvider {
  @Override
  public BugTrackDate now() {
    return new BugTrackInstantDate();
  }
}
