package com.ciplnew.bugtracking.android.ndk;

import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage;
import com.ciplnew.bugtracking.protocol.SdkVersion;
import org.jetbrains.annotations.Nullable;

/**
 * Util class to make BugTrackNdk testable, as BugTrackNdk inits native libraries and it breaks on init.
 */
final class BugTrackNdkUtil {

  static {
    BugTrackIntegrationPackageStorage.getInstance()
        .addPackage("maven:io.github.cipl-sheik:bugtrack-android-ndk", BuildConfig.VERSION_NAME);
  }

  private BugTrackNdkUtil() {}

  /**
   * Adds the bugtrack-android-ndk package into the package list
   *
   * @param sdkVersion the SdkVersion object
   */
  static void addPackage(@Nullable final SdkVersion sdkVersion) {
    if (sdkVersion == null) {
      return;
    }
    sdkVersion.addPackage("maven:io.github.cipl-sheik:bugtrack-android-ndk", BuildConfig.VERSION_NAME);
  }
}
