package com.ciplnew.bugtracking.spring.jakarta

import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.test.initForTest
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class BugTrackTaskDecoratorTest {
  private val dsn = "http://key@localhost/proj"
  private lateinit var executor: ExecutorService

  @BeforeTest
  fun beforeTest() {
    executor = Executors.newSingleThreadExecutor()
  }

  @AfterTest
  fun afterTest() {
    BugTrack.close()
    executor.shutdown()
  }

  @Test
  fun `scopes is reset to its state within the thread after decoration is done`() {
    initForTest { it.dsn = dsn }

    val sut = BugTrackTaskDecorator()

    val mainScopes = BugTrack.getCurrentScopes()
    val threadedScopes = BugTrack.getCurrentScopes().forkedCurrentScope("test")

    executor.submit { BugTrack.setCurrentScopes(threadedScopes) }.get()

    assertEquals(mainScopes, BugTrack.getCurrentScopes())

    val callableFuture =
      executor.submit(
        sut.decorate {
          assertNotEquals(mainScopes, BugTrack.getCurrentScopes())
          assertNotEquals(threadedScopes, BugTrack.getCurrentScopes())
        },
      )

    callableFuture.get()

    executor
      .submit {
        assertNotEquals(mainScopes, BugTrack.getCurrentScopes())
        assertEquals(threadedScopes, BugTrack.getCurrentScopes())
      }
      .get()
  }
}
