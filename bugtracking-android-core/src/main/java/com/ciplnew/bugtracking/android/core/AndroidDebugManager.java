package com.ciplnew.bugtracking.android.core;

import android.os.Debug;
import com.ciplnew.bugtracking.IDebugManager;
import org.jetbrains.annotations.ApiStatus;

@ApiStatus.Internal
public final class AndroidDebugManager implements IDebugManager {

  @Override
  public boolean isDebuggerConnected() {
    return Debug.isDebuggerConnected() || Debug.waitingForDebugger();
  }
}
