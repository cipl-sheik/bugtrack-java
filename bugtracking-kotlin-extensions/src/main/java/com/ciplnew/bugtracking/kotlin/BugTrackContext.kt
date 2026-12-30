package com.ciplnew.bugtracking.kotlin

import com.ciplnew.bugtracking.IScopes
import com.ciplnew.bugtracking.BugTrack
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CopyableThreadContextElement

/** BugTrack context element for [CoroutineContext]. */
public class BugTrackContext(private val scopes: IScopes = BugTrack.forkedCurrentScope("coroutine")) :
  AbstractCoroutineContextElement(Key), CopyableThreadContextElement<IScopes> {
  private companion object Key : CoroutineContext.Key<BugTrackContext>

  @SuppressWarnings("deprecation")
  override fun copyForChild(): CopyableThreadContextElement<IScopes> =
    BugTrackContext(scopes.forkedCurrentScope("coroutine.child"))

  @SuppressWarnings("deprecation")
  override fun mergeForChild(overwritingElement: CoroutineContext.Element): CoroutineContext =
    overwritingElement[Key] ?: BugTrackContext(scopes.forkedCurrentScope("coroutine.child"))

  override fun updateThreadContext(context: CoroutineContext): IScopes {
    val oldState = BugTrack.getCurrentScopes()
    BugTrack.setCurrentScopes(scopes)
    return oldState
  }

  override fun restoreThreadContext(context: CoroutineContext, oldState: IScopes) {
    BugTrack.setCurrentScopes(oldState)
  }
}
