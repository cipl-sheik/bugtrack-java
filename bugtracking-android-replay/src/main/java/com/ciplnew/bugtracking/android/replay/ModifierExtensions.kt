package com.ciplnew.bugtracking.android.replay

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import com.ciplnew.bugtracking.android.replay.BugTrackReplayModifiers.BugTrackPrivacy

public object BugTrackReplayModifiers {
  public val BugTrackPrivacy: SemanticsPropertyKey<String> =
    SemanticsPropertyKey<String>(
      name = "BugTrackPrivacy",
      mergePolicy = { parentValue, _ -> parentValue },
    )
}

public fun Modifier.bugtrackingReplayMask(): Modifier =
  semantics(properties = { this[BugTrackPrivacy] = "mask" })

public fun Modifier.bugtrackingReplayUnmask(): Modifier =
  semantics(properties = { this[BugTrackPrivacy] = "unmask" })
