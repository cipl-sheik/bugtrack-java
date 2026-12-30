package com.ciplnew.bugtracking.test

import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.BugTrack.OptionsConfiguration
import com.ciplnew.bugtracking.BugTrackOptions

fun initForTest(optionsConfiguration: OptionsConfiguration<BugTrackOptions>) {
  BugTrack.init {
    applyTestOptions(it)
    optionsConfiguration.configure(it)
  }
}

fun initForTest(optionsConfiguration: OptionsConfiguration<BugTrackOptions>, globalHubMode: Boolean) {
  BugTrack.init(
    {
      applyTestOptions(it)
      optionsConfiguration.configure(it)
    },
    globalHubMode,
  )
}

fun initForTest(dsn: String) {
  BugTrack.init {
    applyTestOptions(it)
    it.dsn = dsn
  }
}

fun initForTest(options: BugTrackOptions) {
  applyTestOptions(options)
  BugTrack.init(options)
}

fun initForTest() {
  BugTrack.init()
}

fun applyTestOptions(options: BugTrackOptions) {
  options.shutdownTimeoutMillis = 0
  options.sessionFlushTimeoutMillis = 0
}
