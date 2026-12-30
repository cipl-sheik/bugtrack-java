package com.ciplnew.bugtracking.android.fragment

import kotlin.test.Test
import kotlin.test.assertEquals

class FragmentLifecycleStateTest {
  @Test
  fun `states contains all states`() {
    assertEquals(FragmentLifecycleState.states, FragmentLifecycleState.values().toSet())
  }
}
