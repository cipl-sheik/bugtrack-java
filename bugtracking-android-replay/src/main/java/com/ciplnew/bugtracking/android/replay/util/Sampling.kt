package com.ciplnew.bugtracking.android.replay.util

import com.ciplnew.bugtracking.util.Random

internal fun Random.sample(rate: Double?): Boolean {
  if (rate != null) {
    return !(rate < this.nextDouble()) // bad luck
  }
  return false
}
