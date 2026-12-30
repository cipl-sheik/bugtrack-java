package com.ciplnew.bugtracking.android.replay.util

import com.ciplnew.bugtracking.IBugTrackExecutorService
import com.ciplnew.bugtracking.BugTrackLevel.ERROR
import com.ciplnew.bugtracking.BugTrackOptions
import java.util.concurrent.Future

internal fun IBugTrackExecutorService.submitSafely(
  options: BugTrackOptions,
  taskName: String,
  task: Runnable,
): Future<*>? =
  try {
    submit {
      try {
        task.run()
      } catch (e: Throwable) {
        options.logger.log(ERROR, "Failed to execute task $taskName", e)
      }
    }
  } catch (e: Throwable) {
    options.logger.log(ERROR, "Failed to submit task $taskName to executor", e)
    null
  }
