package com.ciplnew.bugtracking

import com.ciplnew.bugtracking.test.initForTest
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class BugTrackWrapperTest {
  private val dsn = "http://key@localhost/proj"
  private lateinit var executor: ExecutorService

  @BeforeTest
  fun beforeTest() {
    executor = Executors.newSingleThreadExecutor()
  }

  @AfterTest
  fun afterTest() {
    executor.shutdown()
    BugTrack.close()
    BugTrackCrashLastRunState.getInstance().reset()
  }

  @Test
  fun `scopes is reset to state within the thread after isolated supply is done`() {
    initForTest {
      it.dsn = dsn
      it.beforeSend = BugTrackOptions.BeforeSendCallback { event, hint -> event }
    }

    val mainScopes = BugTrack.getCurrentScopes()
    val threadedScopes = BugTrack.getCurrentScopes().forkedCurrentScope("test")

    executor.submit { BugTrack.setCurrentScopes(threadedScopes) }.get()

    assertEquals(mainScopes, BugTrack.getCurrentScopes())

    val callableFuture =
      CompletableFuture.supplyAsync(
        BugTrackWrapper.wrapSupplier {
          assertNotEquals(mainScopes, BugTrack.getCurrentScopes())
          assertNotEquals(threadedScopes, BugTrack.getCurrentScopes())
          "Result 1"
        },
        executor,
      )

    callableFuture.join()

    executor
      .submit {
        assertNotEquals(mainScopes, BugTrack.getCurrentScopes())
        assertEquals(threadedScopes, BugTrack.getCurrentScopes())
      }
      .get()
  }

  @Test
  fun `wrapped supply async isolates Scopes`() {
    val capturedEvents = mutableListOf<BugTrackEvent>()

    initForTest {
      it.dsn = dsn
      it.beforeSend = BugTrackOptions.BeforeSendCallback { event, hint ->
        capturedEvents.add(event)
        event
      }
    }

    BugTrack.addBreadcrumb("MyOriginalBreadcrumbBefore")
    BugTrack.captureMessage("OriginalMessageBefore")

    val callableFuture =
      CompletableFuture.supplyAsync(
        BugTrackWrapper.wrapSupplier {
          Thread.sleep(20)
          BugTrack.addBreadcrumb("MyClonedBreadcrumb")
          BugTrack.captureMessage("ClonedMessage")
          "Result 1"
        },
        executor,
      )

    val callableFuture2 =
      CompletableFuture.supplyAsync(
        BugTrackWrapper.wrapSupplier {
          Thread.sleep(10)
          BugTrack.addBreadcrumb("MyClonedBreadcrumb2")
          BugTrack.captureMessage("ClonedMessage2")
          "Result 2"
        },
        executor,
      )

    BugTrack.addBreadcrumb("MyOriginalBreadcrumb")
    BugTrack.captureMessage("OriginalMessage")

    callableFuture.join()
    callableFuture2.join()

    val mainEvent = capturedEvents.firstOrNull { it.message?.formatted == "OriginalMessage" }
    val clonedEvent = capturedEvents.firstOrNull { it.message?.formatted == "ClonedMessage" }
    val clonedEvent2 = capturedEvents.firstOrNull { it.message?.formatted == "ClonedMessage2" }

    assertEquals(2, mainEvent?.breadcrumbs?.size)
    assertEquals(2, clonedEvent?.breadcrumbs?.size)
    assertEquals(2, clonedEvent2?.breadcrumbs?.size)
  }

  @Test
  fun `wrapped callable isolates Scopes`() {
    val capturedEvents = mutableListOf<BugTrackEvent>()

    initForTest {
      it.dsn = dsn
      it.beforeSend = BugTrackOptions.BeforeSendCallback { event, hint ->
        capturedEvents.add(event)
        event
      }
    }

    BugTrack.addBreadcrumb("MyOriginalBreadcrumbBefore")
    BugTrack.captureMessage("OriginalMessageBefore")
    println(Thread.currentThread().name)

    val future1 =
      executor.submit(
        BugTrackWrapper.wrapCallable {
          Thread.sleep(20)
          BugTrack.addBreadcrumb("MyClonedBreadcrumb")
          BugTrack.captureMessage("ClonedMessage")
          "Result 1"
        },
      )

    val future2 =
      executor.submit(
        BugTrackWrapper.wrapCallable {
          Thread.sleep(10)
          BugTrack.addBreadcrumb("MyClonedBreadcrumb2")
          BugTrack.captureMessage("ClonedMessage2")
          "Result 2"
        },
      )

    BugTrack.addBreadcrumb("MyOriginalBreadcrumb")
    BugTrack.captureMessage("OriginalMessage")

    future1.get()
    future2.get()

    val mainEvent = capturedEvents.firstOrNull { it.message?.formatted == "OriginalMessage" }
    val clonedEvent = capturedEvents.firstOrNull { it.message?.formatted == "ClonedMessage" }
    val clonedEvent2 = capturedEvents.firstOrNull { it.message?.formatted == "ClonedMessage2" }

    assertEquals(2, mainEvent?.breadcrumbs?.size)
    assertEquals(2, clonedEvent?.breadcrumbs?.size)
    assertEquals(2, clonedEvent2?.breadcrumbs?.size)
  }

  @Test
  fun `scopes is reset to state within the thread after isolated callable is done`() {
    initForTest { it.dsn = dsn }

    val mainScopes = BugTrack.getCurrentScopes()
    val threadedScopes = BugTrack.getCurrentScopes().forkedCurrentScope("test")

    executor.submit { BugTrack.setCurrentScopes(threadedScopes) }.get()

    assertEquals(mainScopes, BugTrack.getCurrentScopes())

    val callableFuture =
      executor.submit(
        BugTrackWrapper.wrapCallable {
          assertNotEquals(mainScopes, BugTrack.getCurrentScopes())
          assertNotEquals(threadedScopes, BugTrack.getCurrentScopes())
          "Result 1"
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
  fun `wrapped runnable isolates Scopes`() {
    val capturedEvents = mutableListOf<BugTrackEvent>()

    initForTest {
      it.dsn = dsn
      it.beforeSend = BugTrackOptions.BeforeSendCallback { event, hint ->
        capturedEvents.add(event)
        event
      }
    }

    BugTrack.addBreadcrumb("MyOriginalBreadcrumbBefore")
    BugTrack.captureMessage("OriginalMessageBefore")
    println(Thread.currentThread().name)

    val future1 =
      executor.submit(
        BugTrackWrapper.wrapRunnable {
          Thread.sleep(20)
          BugTrack.addBreadcrumb("MyClonedBreadcrumb")
          BugTrack.captureMessage("ClonedMessage")
          "Result 1"
        },
      )

    val future2 =
      executor.submit(
        BugTrackWrapper.wrapRunnable {
          Thread.sleep(10)
          BugTrack.addBreadcrumb("MyClonedBreadcrumb2")
          BugTrack.captureMessage("ClonedMessage2")
          "Result 2"
        },
      )

    BugTrack.addBreadcrumb("MyOriginalBreadcrumb")
    BugTrack.captureMessage("OriginalMessage")

    future1.get()
    future2.get()

    val mainEvent = capturedEvents.firstOrNull { it.message?.formatted == "OriginalMessage" }
    val clonedEvent = capturedEvents.firstOrNull { it.message?.formatted == "ClonedMessage" }
    val clonedEvent2 = capturedEvents.firstOrNull { it.message?.formatted == "ClonedMessage2" }

    assertEquals(2, mainEvent?.breadcrumbs?.size)
    assertEquals(2, clonedEvent?.breadcrumbs?.size)
    assertEquals(2, clonedEvent2?.breadcrumbs?.size)
  }

  @Test
  fun `scopes is reset to state within the thread after isolated runnable is done`() {
    initForTest { it.dsn = dsn }

    val mainScopes = BugTrack.getCurrentScopes()
    val threadedScopes = BugTrack.getCurrentScopes().forkedCurrentScope("test")

    executor.submit { BugTrack.setCurrentScopes(threadedScopes) }.get()

    assertEquals(mainScopes, BugTrack.getCurrentScopes())

    val runnableFuture =
      executor.submit(
        BugTrackWrapper.wrapRunnable {
          assertNotEquals(mainScopes, BugTrack.getCurrentScopes())
          assertNotEquals(threadedScopes, BugTrack.getCurrentScopes())
          "Result 1"
        },
      )

    runnableFuture.get()

    executor
      .submit {
        assertNotEquals(mainScopes, BugTrack.getCurrentScopes())
        assertEquals(threadedScopes, BugTrack.getCurrentScopes())
      }
      .get()
  }
}
