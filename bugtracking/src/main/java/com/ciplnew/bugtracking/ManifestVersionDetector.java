package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.internal.ManifestVersionReader;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

@ApiStatus.Internal
public final class ManifestVersionDetector implements IVersionDetector {

  private final @NotNull BugTrackOptions options;

  public ManifestVersionDetector(final @NotNull BugTrackOptions options) {
    this.options = options;
  }

  @Override
  public boolean checkForMixedVersions() {
    ManifestVersionReader.getInstance().readManifestFiles();
    return BugTrackIntegrationPackageStorage.getInstance()
        .checkForMixedVersions(options.getFatalLogger());
  }
}
