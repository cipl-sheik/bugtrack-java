package com.ciplnew.bugtracking.util;

import com.ciplnew.bugtracking.IBugTrackLifecycleToken;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@ApiStatus.Internal
public final class LifecycleHelper {

  public static void close(final @Nullable Object tokenObject) {
    if (tokenObject instanceof IBugTrackLifecycleToken) {
      final @NotNull IBugTrackLifecycleToken token = (IBugTrackLifecycleToken) tokenObject;
      token.close();
    }
  }
}
