package com.ciplnew.bugtracking.util;

import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

@ApiStatus.Internal
public final class IntegrationUtils {

  public static void addIntegrationToSdkVersion(final @NotNull String name) {
    BugTrackIntegrationPackageStorage.getInstance().addIntegration(name);
  }
}
