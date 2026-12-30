package com.ciplnew.bugtracking.samples.android

import com.ciplnew.bugtracking.kotlin.BugTrackContext
import com.ciplnew.bugtracking.kotlin.BugTrackCoroutineExceptionHandler
import java.lang.RuntimeException
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch

object CoroutinesUtil {
  fun throwInCoroutine() {
    GlobalScope.launch(BugTrackContext() + BugTrackCoroutineExceptionHandler()) {
      throw RuntimeException("Exception in coroutine")
    }
  }
}
