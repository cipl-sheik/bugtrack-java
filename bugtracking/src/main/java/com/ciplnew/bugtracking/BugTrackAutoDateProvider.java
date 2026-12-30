package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.util.Platform;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

@ApiStatus.Internal
public final class BugTrackAutoDateProvider implements BugTrackDateProvider {

  private final @NotNull BugTrackDateProvider dateProvider;

  public BugTrackAutoDateProvider() {
    if (checkInstantAvailabilityAndPrecision()) {
      dateProvider = new BugTrackInstantDateProvider();
    } else {
      dateProvider = new BugTrackNanotimeDateProvider();
    }
  }

  @Override
  @NotNull
  public BugTrackDate now() {
    return dateProvider.now();
  }

  /**
   * Check for Java 9+ because older versions only offer ms precision for {@link java.time.Instant}.
   * This class should not be used for Android as it cannot check Android API level.
   *
   * @return true if Instant offers high precision and this is not Android
   */
  private static boolean checkInstantAvailabilityAndPrecision() {
    return Platform.isJvm() && Platform.isJavaNinePlus();
  }
}
