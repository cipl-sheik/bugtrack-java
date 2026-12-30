package com.ciplnew.bugtracking

class CustomEventProcessor : EventProcessor {
  override fun process(event: BugTrackEvent, hint: Hint): BugTrackEvent? = null
}
