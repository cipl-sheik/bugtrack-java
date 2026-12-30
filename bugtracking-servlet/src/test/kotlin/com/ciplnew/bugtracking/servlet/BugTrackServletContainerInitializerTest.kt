package com.ciplnew.bugtracking.servlet

import java.util.EventListener
import javax.servlet.ServletContext
import kotlin.test.Test
import org.assertj.core.api.Assertions.assertThat
import org.mockito.kotlin.check
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

class BugTrackServletContainerInitializerTest {
  private val initializer = BugTrackServletContainerInitializer()

  @Test
  fun `adds BugTrackServletRequestListener on startup`() {
    val servletContext = mock<ServletContext>()
    initializer.onStartup(null, servletContext)
    verify(servletContext)
      .addListener(
        check { it: Class<out EventListener> ->
          assertThat(it).isEqualTo(BugTrackServletRequestListener::class.java)
        },
      )
  }
}
