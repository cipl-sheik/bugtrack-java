package com.ciplnew.bugtracking.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import com.ciplnew.bugtracking.Breadcrumb
import com.ciplnew.bugtracking.ITransaction
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage
import com.ciplnew.bugtracking.BugTrackOptions
import com.ciplnew.bugtracking.android.navigation.BugTrackNavigationListener
import com.ciplnew.bugtracking.util.IntegrationUtils.addIntegrationToSdkVersion

private const val TRACE_ORIGIN_APPENDIX = "jetpack_compose"

internal class BugTrackLifecycleObserver(
  private val navController: NavController,
  private val navListener: NavController.OnDestinationChangedListener =
    BugTrackNavigationListener(traceOriginAppendix = TRACE_ORIGIN_APPENDIX),
) : LifecycleEventObserver {
  private companion object {
    init {
      BugTrackIntegrationPackageStorage.getInstance()
        .addPackage("maven:io.github.cipl-sheik:bugtracking-compose", BuildConfig.VERSION_NAME)
    }
  }

  init {
    addIntegrationToSdkVersion("ComposeNavigation")
  }

  override fun onStateChanged(source: LifecycleOwner, event: Lifecycle.Event) {
    if (event == Lifecycle.Event.ON_RESUME) {
      navController.addOnDestinationChangedListener(navListener)
    } else if (event == Lifecycle.Event.ON_PAUSE) {
      navController.removeOnDestinationChangedListener(navListener)
    }
  }

  fun dispose() {
    navController.removeOnDestinationChangedListener(navListener)
  }
}

/**
 * A [DisposableEffect] that captures a [Breadcrumb] and starts an [ITransaction] and sends them to
 * BugTrack for every navigation event when being attached to the respective [NavHostController].
 *
 * @param navListener An instance of a [BugTrackNavigationListener] that is shared with other bugtracking
 *   integrations, like the fragment navigation integration.
 */
@Composable
@NonRestartableComposable
public fun NavHostController.withBugTrackObservableEffect(
  navListener: BugTrackNavigationListener,
): NavHostController {
  val navListenerSnapshot by rememberUpdatedState(navListener)

  // As described in
  // https://developer.android.com/codelabs/jetpack-compose-advanced-state-side-effects#6
  val lifecycle = LocalLifecycleOwner.current.lifecycle
  DisposableEffect(lifecycle, this) {
    val observer =
      BugTrackLifecycleObserver(this@withBugTrackObservableEffect, navListener = navListenerSnapshot)

    lifecycle.addObserver(observer)

    onDispose {
      observer.dispose()
      lifecycle.removeObserver(observer)
    }
  }
  return this
}

/**
 * A [DisposableEffect] that captures a [Breadcrumb] and starts an [ITransaction] and sends them to
 * BugTrack for every navigation event when being attached to the respective [NavHostController]. This
 * version of withBugTrackObservableEffect should be used if you are working purely with Compose.
 *
 * @param enableNavigationBreadcrumbs Whether the integration should capture breadcrumbs for
 *   navigation events.
 * @param enableNavigationTracing Whether the integration should start a new [ITransaction] with
 *   [BugTrackOptions.idleTimeout] for navigation events.
 */
@Composable
@NonRestartableComposable
public fun NavHostController.withBugTrackObservableEffect(
  enableNavigationBreadcrumbs: Boolean = true,
  enableNavigationTracing: Boolean = true,
): NavHostController {
  val enableBreadcrumbsSnapshot by rememberUpdatedState(enableNavigationBreadcrumbs)
  val enableTracingSnapshot by rememberUpdatedState(enableNavigationTracing)

  return withBugTrackObservableEffect(
    navListener =
      BugTrackNavigationListener(
        enableNavigationBreadcrumbs = enableBreadcrumbsSnapshot,
        enableNavigationTracing = enableTracingSnapshot,
        traceOriginAppendix = TRACE_ORIGIN_APPENDIX,
      ),
  )
}

/**
 * A [DisposableEffect] that captures a [Breadcrumb] and starts an [ITransaction] and sends them to
 * BugTrack for every navigation event when being attached to the respective [NavHostController].
 *
 * Used by the bugtracking android gradle plugin for Jetpack Compose instrumentation.
 */
@Composable
internal fun NavHostController.withBugTrackObservableEffect(): NavHostController =
  withBugTrackObservableEffect(enableNavigationBreadcrumbs = true, enableNavigationTracing = true)
