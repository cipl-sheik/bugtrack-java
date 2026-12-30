package com.ciplnew.bugtracking.samples.android;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/**
 * A manifest-declared broadcast receiver for testing standalone app starts.
 *
 * <p>Test with:
 *
 * <pre>{@code
 * adb shell am force-stop com.ciplnew.bugtracking.samples.android && \
 * adb shell am broadcast -a com.ciplnew.bugtracking.samples.android.TEST_BROADCAST \
 *   -n com.ciplnew.bugtracking.samples.android/.TestBroadcastReceiver
 * }</pre>
 */
public class TestBroadcastReceiver extends BroadcastReceiver {
  private static final String TAG = "BugTrackAppStart";

  @Override
  public void onReceive(Context context, Intent intent) {
    Log.d(TAG, "TestBroadcastReceiver.onReceive() called - no activity will launch");
  }
}
