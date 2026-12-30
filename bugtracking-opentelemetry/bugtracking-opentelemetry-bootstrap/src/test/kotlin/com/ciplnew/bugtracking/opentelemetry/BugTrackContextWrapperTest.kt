package com.ciplnew.bugtracking.opentelemetry

import io.opentelemetry.context.Context
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.opentelemetry.BugTrackOtelKeys.BUGTRACK_SCOPES_KEY
import junit.framework.TestCase.assertNull
import junit.framework.TestCase.assertTrue
import kotlin.test.Test

class BugTrackContextWrapperTest {

  @Test
  fun `ensure noop scopes are not stored on Context`() {
    val context = Context.root()
    assertNull(context.get(BUGTRACK_SCOPES_KEY))
    assertTrue(BugTrack.getCurrentScopes().isNoOp)
    val wrappedContext = BugTrackContextWrapper.wrap(context)
    assertNull(wrappedContext.get(BUGTRACK_SCOPES_KEY))
  }
}
