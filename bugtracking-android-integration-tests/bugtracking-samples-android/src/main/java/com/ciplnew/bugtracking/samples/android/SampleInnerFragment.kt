package com.ciplnew.bugtracking.samples.android

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.samples.android.databinding.FragmentSampleInnerBinding

class SampleInnerFragment : Fragment() {
  override fun onCreateView(
    inflater: LayoutInflater,
    container: ViewGroup?,
    savedInstanceState: Bundle?,
  ): View =
    FragmentSampleInnerBinding.inflate(inflater)
      .apply {
        this.sendMessage.setOnClickListener {
          BugTrack.captureMessage("Some message from inner Fragment Lifecycle events in breadcrumbs.")
        }
      }
      .root

  companion object {
    @JvmStatic fun newInstance() = SampleInnerFragment()
  }
}
