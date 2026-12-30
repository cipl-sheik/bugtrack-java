package com.ciplnew.bugtracking

import com.ciplnew.bugtracking.test.getProperty
import java.util.concurrent.BlockingQueue
import java.util.concurrent.Callable
import java.util.concurrent.CancellationException
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.awaitility.kotlin.await
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class BugTrackExecutorServiceTest {
  @Test
  fun `BugTrackExecutorService forwards submit call to ExecutorService`() {
    val executor = mock<ScheduledThreadPoolExecutor> { on { queue } doReturn LinkedBlockingQueue() }
    val bugtrackingExecutor = BugTrackExecutorService(executor, null)
    bugtrackingExecutor.submit {}
    verify(executor).submit(any())
  }

  @Test
  fun `BugTrackExecutorService forwards schedule call to ExecutorService`() {
    val executor = mock<ScheduledThreadPoolExecutor> { on { queue } doReturn LinkedBlockingQueue() }
    val bugtrackingExecutor = BugTrackExecutorService(executor, null)
    bugtrackingExecutor.schedule({}, 0L)
    verify(executor).schedule(any(), any(), any())
  }

  @Test
  fun `BugTrackExecutorService forwards close call to ExecutorService`() {
    val executor = mock<ScheduledThreadPoolExecutor>()
    val bugtrackingExecutor = BugTrackExecutorService(executor, null)
    whenever(executor.isShutdown).thenReturn(false)
    whenever(executor.awaitTermination(any(), any())).thenReturn(true)
    bugtrackingExecutor.close(15000)
    verify(executor).shutdown()
  }

  @Test
  fun `BugTrackExecutorService forwards close and call shutdownNow if not enough time`() {
    val executor = mock<ScheduledThreadPoolExecutor>()
    val bugtrackingExecutor = BugTrackExecutorService(executor, null)
    whenever(executor.isShutdown).thenReturn(false)
    whenever(executor.awaitTermination(any(), any())).thenReturn(false)
    bugtrackingExecutor.close(15000)
    verify(executor).shutdownNow()
  }

  @Test
  fun `BugTrackExecutorService forwards close and call shutdownNow if await throws`() {
    val executor = mock<ScheduledThreadPoolExecutor>()
    val bugtrackingExecutor = BugTrackExecutorService(executor, null)
    whenever(executor.isShutdown).thenReturn(false)
    whenever(executor.awaitTermination(any(), any())).thenThrow(InterruptedException())
    bugtrackingExecutor.close(15000)
    verify(executor).shutdownNow()
  }

  @Test
  fun `BugTrackExecutorService forwards close but do not shutdown if its already closed`() {
    val executor = mock<ScheduledThreadPoolExecutor>()
    val bugtrackingExecutor = BugTrackExecutorService(executor, null)
    whenever(executor.isShutdown).thenReturn(true)
    bugtrackingExecutor.close(15000)
    verify(executor, never()).shutdown()
  }

  @Test
  fun `BugTrackExecutorService forwards close call to ExecutorService and close it`() {
    val executor = ScheduledThreadPoolExecutor(1)
    val bugtrackingExecutor = BugTrackExecutorService(executor, null)
    bugtrackingExecutor.close(15000)
    assertTrue(executor.isShutdown)
  }

  @Test
  fun `BugTrackExecutorService executes runnable`() {
    val bugtrackingExecutor = BugTrackExecutorService()
    val atomicBoolean = AtomicBoolean(true)
    bugtrackingExecutor.submit { atomicBoolean.set(false) }
    await.untilFalse(atomicBoolean)
    bugtrackingExecutor.close(15000)
  }

  @Test
  fun `BugTrackExecutorService enables removeOnCancelPolicy when requested`() {
    val bugtrackingExecutor = BugTrackExecutorService(null, true, 30, TimeUnit.SECONDS)
    val executor = bugtrackingExecutor.getProperty<ScheduledThreadPoolExecutor>("executorService")
    assertTrue(executor.removeOnCancelPolicy)
    bugtrackingExecutor.close(15000)
  }

  @Test
  fun `BugTrackExecutorService does not enable removeOnCancelPolicy by default`() {
    val bugtrackingExecutor = BugTrackExecutorService(null)
    val executor = bugtrackingExecutor.getProperty<ScheduledThreadPoolExecutor>("executorService")
    assertFalse(executor.removeOnCancelPolicy)
    bugtrackingExecutor.close(15000)
  }

  @Test
  fun `BugTrackExecutorService isClosed returns true if executor is shutdown`() {
    val executor = mock<ScheduledThreadPoolExecutor>()
    val bugtrackingExecutor = BugTrackExecutorService(executor, null)
    whenever(executor.isShutdown).thenReturn(true)
    assertTrue(bugtrackingExecutor.isClosed)
  }

  @Test
  fun `BugTrackExecutorService isClosed returns false if executor is not shutdown`() {
    val executor = mock<ScheduledThreadPoolExecutor>()
    val bugtrackingExecutor = BugTrackExecutorService(executor, null)
    whenever(executor.isShutdown).thenReturn(false)
    assertFalse(bugtrackingExecutor.isClosed)
  }

  @Test
  fun `BugTrackExecutorService submit runnable returns cancelled future when queue size exceeds limit`() {
    val queue = mock<BlockingQueue<Runnable>>()
    whenever(queue.size).thenReturn(272) // Above MAX_QUEUE_SIZE (271)

    val executor = mock<ScheduledThreadPoolExecutor> { on { getQueue() } doReturn queue }

    val options = mock<BugTrackOptions>()
    val logger = mock<ILogger>()
    whenever(options.logger).thenReturn(logger)

    val bugtrackingExecutor = BugTrackExecutorService(executor, options)
    val future = bugtrackingExecutor.submit {}

    assertTrue(future.isCancelled)
    assertTrue(future.isDone)
    assertFailsWith<CancellationException> { future.get() }
    verify(executor, never()).submit(any<Runnable>())
    verify(logger).log(any<BugTrackLevel>(), any<String>())
  }

  @Test
  fun `BugTrackExecutorService submit runnable accepts when queue size is within limit`() {
    val queue = mock<BlockingQueue<Runnable>>()
    whenever(queue.size).thenReturn(270) // Below MAX_QUEUE_SIZE (271)

    val executor = mock<ScheduledThreadPoolExecutor> { on { getQueue() } doReturn queue }

    val bugtrackingExecutor = BugTrackExecutorService(executor, null)
    bugtrackingExecutor.submit {}

    verify(executor).submit(any<Runnable>())
  }

  @Test
  fun `BugTrackExecutorService submit callable returns cancelled future when queue size exceeds limit`() {
    val queue = mock<BlockingQueue<Runnable>>()
    whenever(queue.size).thenReturn(272) // Above MAX_QUEUE_SIZE (271)

    val executor = mock<ScheduledThreadPoolExecutor> { on { getQueue() } doReturn queue }

    val options = mock<BugTrackOptions>()
    val logger = mock<ILogger>()
    whenever(options.logger).thenReturn(logger)

    val bugtrackingExecutor = BugTrackExecutorService(executor, options)
    val future = bugtrackingExecutor.submit(Callable { "result" })

    assertTrue(future.isCancelled)
    assertTrue(future.isDone)
    assertFailsWith<CancellationException> { future.get() }
    verify(executor, never()).submit(any<Callable<String>>())
    verify(logger).log(any<BugTrackLevel>(), any<String>())
  }

  @Test
  fun `BugTrackExecutorService submit callable accepts when queue size is within limit`() {
    val queue = mock<BlockingQueue<Runnable>>()
    whenever(queue.size).thenReturn(270) // Below MAX_QUEUE_SIZE (271)

    val executor = mock<ScheduledThreadPoolExecutor> { on { getQueue() } doReturn queue }

    val bugtrackingExecutor = BugTrackExecutorService(executor, null)
    bugtrackingExecutor.submit(Callable { "result" })

    verify(executor).submit(any<Callable<String>>())
  }

  @Test
  fun `BugTrackExecutorService schedule accepts when queue size is within limit`() {
    val queue = mock<BlockingQueue<Runnable>>()
    whenever(queue.size).thenReturn(270) // Below MAX_QUEUE_SIZE (271)

    val executor = mock<ScheduledThreadPoolExecutor> { on { getQueue() } doReturn queue }

    val bugtrackingExecutor = BugTrackExecutorService(executor, null)
    bugtrackingExecutor.schedule({}, 1000L)

    verify(executor).schedule(any<Runnable>(), any(), any())
  }

  @Test
  fun `BugTrackExecutorService schedules any number of job`() {
    val executor = ScheduledThreadPoolExecutor(1)
    val bugtrackingExecutor = BugTrackExecutorService(executor, null)
    // Post 1k jobs after 1 day, to test they are all accepted
    repeat(1000) { bugtrackingExecutor.schedule({}, TimeUnit.DAYS.toMillis(1)) }
    assertEquals(1000, executor.queue.size)
  }

  @Test
  fun `BugTrackExecutorService purges cancelled jobs when limit is reached`() {
    val executor = ScheduledThreadPoolExecutor(1)
    val bugtrackingExecutor = BugTrackExecutorService(executor, null)
    // Post 1k jobs after 1 day, to test they are all accepted
    repeat(1000) {
      val future = bugtrackingExecutor.schedule({}, TimeUnit.DAYS.toMillis(1))
      future.cancel(true)
    }
    assertEquals(1000, executor.queue.size)

    // Submit should purge cancelled scheduled jobs
    bugtrackingExecutor.submit {}
    // The queue size should be 1, but if the executor thread runs right before we check the size,
    // it returns 0
    assertTrue(executor.queue.size < 2)
  }
}
