package com.ciplnew.bugtracking.android.replay.util

import android.content.Context

internal fun Context.appContext() = this.applicationContext ?: this
