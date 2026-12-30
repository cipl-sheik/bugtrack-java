package com.ciplnew.bugtracking;

import org.jetbrains.annotations.ApiStatus;

@HybridSdkApi
@ApiStatus.Internal
public interface BugTrackDateProvider {
  BugTrackDate now();
}
