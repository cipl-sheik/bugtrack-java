package com.ciplnew.bugtracking.android.ndk

import com.ciplnew.bugtracking.BugTrackOptions
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BugTrackNdkUtilTest {
  @Test
  fun `BugTrackNdk adds the Ndk package into the package list`() {
    val options = BugTrackOptions()
    BugTrackNdkUtil.addPackage(options.sdkVersion)
    assertTrue(
      options.sdkVersion!!.packageSet.any {
        it.name == "maven:io.github.cipl-sheik:bugtracking-android-ndk" && it.version == BuildConfig.VERSION_NAME
      },
    )
  }

  @Test
  fun `BugTrackNdk do not add the Ndk package into the package list`() {
    val options = BugTrackOptions().apply { sdkVersion = null }
    BugTrackNdkUtil.addPackage(options.sdkVersion)

    assertNull(options.sdkVersion?.packageSet)
  }
}
