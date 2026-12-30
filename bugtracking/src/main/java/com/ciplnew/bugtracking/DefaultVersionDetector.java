package com.ciplnew.bugtracking;

import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

@ApiStatus.Internal
public final class DefaultVersionDetector implements IVersionDetector {

  private final @NotNull BugTrackOptions options;

  public DefaultVersionDetector(final @NotNull BugTrackOptions options) {
    this.options = options;
  }

  @Override
  public boolean checkForMixedVersions() {
    return BugTrackIntegrationPackageStorage.getInstance()
        .checkForMixedVersions(options.getFatalLogger());
  }
}
