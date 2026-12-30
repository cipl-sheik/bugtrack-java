package com.ciplnew.bugtracking.kotlin

import com.ciplnew.bugtracking.IScopes
import com.ciplnew.bugtracking.ScopesAdapter
import com.ciplnew.bugtracking.BugTrackEvent
import com.ciplnew.bugtracking.BugTrackLevel
import com.ciplnew.bugtracking.exception.ExceptionMechanismException
import com.ciplnew.bugtracking.protocol.Mechanism
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineExceptionHandler
import org.jetbrains.annotations.ApiStatus

/**
 * Captures exceptions thrown in coroutines (without rethrowing them) and reports them to BugTrack as
 * errors.
 */
@ApiStatus.Experimental
public open class BugTrackCoroutineExceptionHandler(
  private val scopes: IScopes = ScopesAdapter.getInstance(),
) : AbstractCoroutineContextElement(CoroutineExceptionHandler), CoroutineExceptionHandler {
  override fun handleException(context: CoroutineContext, exception: Throwable) {
    val mechanism =
      Mechanism().apply {
        type = "CoroutineExceptionHandler"
        isHandled = true
      }
    // the current thread is not necessarily the one that threw the exception
    val error = ExceptionMechanismException(mechanism, exception, Thread.currentThread())
    val event = BugTrackEvent(error)
    event.level = BugTrackLevel.ERROR
    scopes.captureEvent(event)
  }
}
