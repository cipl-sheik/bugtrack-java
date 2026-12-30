package com.ciplnew.bugtracking.compose

import androidx.lifecycle.Lifecycle
import androidx.navigation.NavController
import com.ciplnew.bugtracking.android.navigation.BugTrackNavigationListener
import kotlin.test.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

internal class BugTrackLifecycleObserverTest {
  class Fixture {
    val navListener = mock<BugTrackNavigationListener>()
    val navController = mock<NavController>()

    fun getSut(): BugTrackLifecycleObserver = BugTrackLifecycleObserver(navController, navListener)
  }

  private val fixture = Fixture()

  @Test
  fun `onResume adds navigation listener`() {
    val sut = fixture.getSut()

    sut.onStateChanged(mock(), Lifecycle.Event.ON_RESUME)

    verify(fixture.navController).addOnDestinationChangedListener(fixture.navListener)
  }

  @Test
  fun `onPause removes navigation listener`() {
    val sut = fixture.getSut()

    sut.onStateChanged(mock(), Lifecycle.Event.ON_PAUSE)

    verify(fixture.navController).removeOnDestinationChangedListener(fixture.navListener)
  }

  @Test
  fun `dispose removes navigation listener`() {
    val sut = fixture.getSut()

    sut.dispose()

    verify(fixture.navController).removeOnDestinationChangedListener(fixture.navListener)
  }
}
