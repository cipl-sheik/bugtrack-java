package com.ciplnew.bugtracking.spring.jakarta.webflux

import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.test.initForTest
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class BugTrackScheduleHookTest {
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
  fun `scopes is reset to its state within the thread after hook is done`() {
    initForTest { it.dsn = dsn }

    val sut = BugTrackScheduleHook()

    val mainScopes = BugTrack.getCurrentScopes()
    val threadedScopes = BugTrack.getCurrentScopes().forkedCurrentScope("test")

    executor.submit { BugTrack.setCurrentScopes(threadedScopes) }.get()

    assertEquals(mainScopes, BugTrack.getCurrentScopes())

    val callableFuture =
      executor.submit(
        sut.apply {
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

  @Test
  fun `known maintenance runnable class names are excluded`() {
    val classNames =
      listOf(
        "reactor.kafka.receiver.internals.ConsumerEventLoop\$PollEvent",
        "reactor.netty.internal.shaded.reactor.pool.SimpleDequePool\$\$Lambda\$42/0x00000001",
        "reactor.netty.internal.shaded.reactor.pool.SimpleDequePool\$\$Lambda/0x00000001",
        "reactor.netty.http.client.Http2Pool\$\$Lambda\$42/0x00000001",
        "reactor.netty.http.client.Http2Pool\$\$Lambda/0x00000001",
        "reactor.netty.resources.PooledConnectionProvider\$\$Lambda\$42/0x00000001",
        "reactor.netty.resources.PooledConnectionProvider\$\$Lambda/0x00000001",
      )

    classNames.forEach { className ->
      assertTrue(BugTrackScheduleHook.isExcluded(className), className)
    }
  }

  @Test
  fun `request carrying runnable class names are not excluded`() {
    val classNames =
      listOf(
        "reactor.netty.http.client.Http2Pool\$Borrower",
        "reactor.netty.internal.shaded.reactor.pool.SimpleDequePool\$QueueBorrowerMono",
        "reactor.pool.SimpleDequePool\$\$Lambda\$42/0x00000001",
        "com.example.RequestTask",
      )

    classNames.forEach { className ->
      assertFalse(BugTrackScheduleHook.isExcluded(className), className)
    }
  }
}
