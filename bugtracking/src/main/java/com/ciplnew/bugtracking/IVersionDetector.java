package com.ciplnew.bugtracking;

public interface IVersionDetector {

  /**
   * Checks whether all installed BugTrack Java SDK dependencies have the same version.
   *
   * @return true if mixed versions have been detected, false if all versions align
   */
  boolean checkForMixedVersions();
}
