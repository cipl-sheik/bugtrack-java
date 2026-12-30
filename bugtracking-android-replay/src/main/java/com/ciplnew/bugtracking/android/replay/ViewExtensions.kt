package com.ciplnew.bugtracking.android.replay

import android.view.View

/** Marks this view to be masked in session replay. */
public fun View.bugtrackingReplayMask() {
  setTag(R.id.bugtracking_privacy, "mask")
}

/**
 * Marks this view to be unmasked in session replay. All its content will be visible in the replay,
 * use with caution.
 */
public fun View.bugtrackingReplayUnmask() {
  setTag(R.id.bugtracking_privacy, "unmask")
}
