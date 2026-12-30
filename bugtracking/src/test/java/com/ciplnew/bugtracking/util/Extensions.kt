package com.ciplnew.bugtracking.util

import com.ciplnew.bugtracking.BugTrackOptions

fun BugTrackOptions.noFlushTimeout(): BugTrackOptions = this.apply { flushTimeoutMillis = 0L }
