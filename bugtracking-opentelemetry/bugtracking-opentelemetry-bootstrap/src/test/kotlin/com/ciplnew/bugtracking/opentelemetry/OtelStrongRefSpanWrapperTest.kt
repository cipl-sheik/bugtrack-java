package com.ciplnew.bugtracking.opentelemetry

import com.google.common.truth.Truth.assertThat
import io.opentelemetry.api.trace.Span
import com.ciplnew.bugtracking.ISpan
import com.ciplnew.bugtracking.BugTrackLongDate
import kotlin.test.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class OtelStrongRefSpanWrapperTest {
  @Test
  fun `startChild with timestamp forwards to delegate`() {
    val delegate = mock<IOtelSpanWrapper>()
    val wrapper = OtelStrongRefSpanWrapper(mock<Span>(), delegate)
    val timestamp = BugTrackLongDate(1234)
    val expectedChild = mock<ISpan>()
    whenever(delegate.startChild("child-op", "description", timestamp)).thenReturn(expectedChild)

    val child = wrapper.startChild("child-op", "description", timestamp)

    verify(delegate).startChild("child-op", "description", timestamp)
    assertThat(child).isSameInstanceAs(expectedChild)
  }
}
