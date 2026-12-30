package com.ciplnew.bugtracking.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.BugTrackFeedbackOptions

@Deprecated("`BugTrackUserFeedbackButton` will be removed in the next major version")
@Composable
public fun BugTrackUserFeedbackButton(
  modifier: Modifier = Modifier,
  text: String = "Report a Bug",
  configurator: BugTrackFeedbackOptions.OptionsConfigurator? = null,
) {
  Button(modifier = modifier, onClick = { BugTrack.feedback().show(configurator) }) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(
        painter = painterResource(id = R.drawable.bugtracking_user_feedback_compose_button_logo_24),
        contentDescription = null,
      )
      Spacer(Modifier.padding(horizontal = 4.dp))
      Text(text = text)
    }
  }
}
