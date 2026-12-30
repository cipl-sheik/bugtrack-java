package com.ciplnew.bugtracking.android.core;

import com.ciplnew.bugtracking.OptionsContainer;
import org.jetbrains.annotations.NotNull;

/**
 * Direct OptionsContainer for BugTrackAndroidOptions that avoids reflective
 * getDeclaredConstructor().newInstance() on the Android startup path.
 */
final class BugTrackAndroidOptionsContainer extends OptionsContainer<BugTrackAndroidOptions> {

  @Override
  public @NotNull BugTrackAndroidOptions createInstance() {
    return new BugTrackAndroidOptions();
  }
}
