package com.ciplnew.bugtracking

import com.ciplnew.bugtracking.clientreport.IClientReportRecorder

class BugTrackOptionsManipulator {
  companion object {
    fun setClientReportRecorder(
      options: BugTrackOptions,
      clientReportRecorder: IClientReportRecorder,
    ) {
      options.clientReportRecorder = clientReportRecorder
    }
  }
}
