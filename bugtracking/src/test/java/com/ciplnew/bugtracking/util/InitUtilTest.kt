package com.ciplnew.bugtracking.util

import com.ciplnew.bugtracking.InitPriority
import com.ciplnew.bugtracking.BugTrackOptions
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InitUtilTest {
  private var previousOptions: BugTrackOptions? = null
  private var newOptions: BugTrackOptions? = null
  private var clientEnabled: Boolean = true

  @BeforeTest
  fun setup() {
    previousOptions = null
    newOptions = null
    clientEnabled = true
  }

  @Test
  fun `first init on empty options goes through`() {
    givenPreviousOptions(BugTrackOptions.empty())
    givenNewOptions(BugTrackOptions().also { it.initPriority = InitPriority.LOWEST })
    givenClientDisabled()

    thenInitIsPerformed()
  }

  @Test
  fun `init with same priority goes through`() {
    givenPreviousOptions(BugTrackOptions().also { it.initPriority = InitPriority.LOWEST })
    givenNewOptions(BugTrackOptions().also { it.initPriority = InitPriority.LOWEST })
    givenClientEnabled()

    thenInitIsPerformed()
  }

  @Test
  fun `init without previous options goes through`() {
    givenPreviousOptions(null)
    givenNewOptions(BugTrackOptions().also { it.initPriority = InitPriority.LOWEST })
    givenClientEnabled()

    thenInitIsPerformed()
  }

  @Test
  fun `init with lower priority is ignored if already initialized`() {
    givenPreviousOptions(BugTrackOptions().also { it.initPriority = InitPriority.LOW })
    givenNewOptions(BugTrackOptions().also { it.initPriority = InitPriority.LOWEST })
    givenClientEnabled()

    thenInitIsIgnored()
  }

  @Test
  fun `init with lower priority goes through if not yet initialized`() {
    givenPreviousOptions(BugTrackOptions().also { it.initPriority = InitPriority.LOW })
    givenNewOptions(BugTrackOptions().also { it.initPriority = InitPriority.LOWEST })
    givenClientDisabled()

    thenInitIsPerformed()
  }

  @Test
  fun `init with lower priority goes through with forceInit if already initialized`() {
    givenPreviousOptions(BugTrackOptions().also { it.initPriority = InitPriority.LOW })
    givenNewOptions(
      BugTrackOptions().also {
        it.initPriority = InitPriority.LOWEST
        it.isForceInit = true
      },
    )
    givenClientEnabled()

    thenInitIsPerformed()
  }

  private fun givenPreviousOptions(options: BugTrackOptions?) {
    previousOptions = options
  }

  private fun givenNewOptions(options: BugTrackOptions?) {
    newOptions = options
  }

  private fun givenClientDisabled() {
    clientEnabled = false
  }

  private fun givenClientEnabled() {
    clientEnabled = true
  }

  private fun thenInitIsPerformed() {
    val shouldInit = InitUtil.shouldInit(previousOptions, newOptions!!, clientEnabled)
    assertTrue(shouldInit)
  }

  private fun thenInitIsIgnored() {
    val shouldInit = InitUtil.shouldInit(previousOptions, newOptions!!, clientEnabled)
    assertFalse(shouldInit)
  }
}
