package com.ciplnew.bugtracking;

import org.jetbrains.annotations.ApiStatus;

@ApiStatus.Internal
public final class BugTrackNanotimeDateProvider implements BugTrackDateProvider {

  @Override
  public BugTrackDate now() {
    return new BugTrackNanotimeDate();
  }
}
