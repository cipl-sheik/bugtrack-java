package com.ciplnew.bugtracking.servlet.jakarta

import jakarta.servlet.ServletContext
import java.util.EventListener
import kotlin.test.Test
import kotlin.test.assertEquals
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
          assertEquals(BugTrackServletRequestListener::class.java, it)
        },
      )
  }
}
