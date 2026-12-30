package com.ciplnew.bugtracking.internal

import com.google.common.truth.Truth.assertThat
import com.ciplnew.bugtracking.IBugTrackExecutorService
import com.ciplnew.bugtracking.NoOpLogger
import com.ciplnew.bugtracking.BugTrackOptions
import com.ciplnew.bugtracking.test.DeferredExecutorService
import com.ciplnew.bugtracking.time.EpochClock
import com.ciplnew.bugtracking.time.JavaMonotonicTicker
import com.ciplnew.bugtracking.time.MonotonicTicker
import com.ciplnew.bugtracking.time.SystemEpochClock
import java.util.concurrent.RejectedExecutionException
import kotlin.test.Test
import kotlin.test.assertFailsWith
import org.mockito.kotlin.any
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.spy
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class InternalServicesTest {

  @Test
  fun `close shuts the executor down`() {
    val executor = mock<IBugTrackExecutorService>()
    val services = InternalServices.builder().executorService(executor).buildForTest()

    services.close(false, 123, NoOpLogger.getInstance())

    verify(executor).close(123)
  }

  @Test
  fun `close on restart lets the executor finish its queued work first`() {
    val executor = spy(DeferredExecutorService())
    val queuedWork = mock<Runnable>()
    executor.submit(queuedWork)
    val services = InternalServices.builder().executorService(executor).buildForTest()

    services.close(true, 123, NoOpLogger.getInstance())
    verify(executor, never()).close(any())

    executor.runAll()
    inOrder(queuedWork, executor) {
      verify(queuedWork).run()
      verify(executor).close(123)
    }
  }

  @Test
  fun `close on restart shuts down right away when the executor rejects the shutdown task`() {
    val executor = mock<IBugTrackExecutorService>()
    whenever(executor.submit(any<Runnable>())).thenThrow(RejectedExecutionException())
    val services = InternalServices.builder().executorService(executor).buildForTest()

    services.close(true, 123, NoOpLogger.getInstance())

    verify(executor).close(123)
  }

  @Test
  fun `executorOrNew does not wait on the executor a re-init is closing`() {
    val closing = mock<IBugTrackExecutorService>()
    val options = BugTrackOptions().apply { executorService = closing }
    InternalServices.setCurrent(InternalServices.builder().executorService(closing).buildForTest())
    try {
      val executor = LegacyOptionsBridge.executorOrNew(options)

      assertThat(executor).isNotSameInstanceAs(closing)
      verify(closing, never()).isClosed
      executor.close(0)
    } finally {
      InternalServices.setCurrent(null)
    }
  }

  @Test
  fun `buildForTest fails on an internal service the test didn't set`() {
    val services = InternalServices.builder().buildForTest()

    val error = assertFailsWith<IllegalStateException> { services.executorService }
    assertThat(error).hasMessageThat().contains("executorService")
  }

  @Test
  fun `the options getter sees the same executor`() {
    val options = BugTrackOptions()

    val services = LegacyOptionsBridge.buildServices(InternalServices.builder(), options)

    assertThat(options.executorService).isSameInstanceAs(services.executorService)
    services.executorService.close(0)
  }

  @Test
  fun `a closed executor from a previous init is replaced`() {
    val closed = mock<IBugTrackExecutorService>()
    whenever(closed.isClosed).thenReturn(true)
    val options = BugTrackOptions().apply { executorService = closed }

    val services = LegacyOptionsBridge.buildServices(InternalServices.builder(), options)

    assertThat(services.executorService).isNotSameInstanceAs(closed)
    services.executorService.close(0)
  }

  @Test
  fun `servicesOf reuses the internal services on the options`() {
    val executor = mock<IBugTrackExecutorService>()
    val options = BugTrackOptions().apply { executorService = executor }

    val services = LegacyOptionsBridge.servicesOf(options)

    assertThat(services.executorService).isSameInstanceAs(executor)
  }

  @Test
  fun `build uses the system clocks when none are set`() {
    val services = InternalServices.builder().executorService(mock()).build(BugTrackOptions())

    assertThat(services.epochClock).isSameInstanceAs(SystemEpochClock.getInstance())
    assertThat(services.monotonicTicker).isSameInstanceAs(JavaMonotonicTicker.getInstance())
  }

  @Test
  fun `buildForTest uses the system clocks when none are set`() {
    val services = InternalServices.builder().buildForTest()

    assertThat(services.epochClock).isSameInstanceAs(SystemEpochClock.getInstance())
    assertThat(services.monotonicTicker).isSameInstanceAs(JavaMonotonicTicker.getInstance())
  }

  @Test
  fun `clocks overridden on an options subclass win over the defaults`() {
    val epochClock = mock<EpochClock>()
    val ticker = mock<MonotonicTicker>()
    val options =
      object : BugTrackOptions() {
        override fun getEpochClock() = epochClock

        override fun getMonotonicTicker() = ticker
      }

    val services =
      LegacyOptionsBridge.buildServices(InternalServices.builder().executorService(mock()), options)

    assertThat(services.epochClock).isSameInstanceAs(epochClock)
    assertThat(services.monotonicTicker).isSameInstanceAs(ticker)
  }

  @Test
  fun `a ticker set by the platform wins over the options'`() {
    val platformTicker = mock<MonotonicTicker>()

    val services =
      LegacyOptionsBridge.buildServices(
        InternalServices.builder().executorService(mock()).monotonicTicker(platformTicker),
        BugTrackOptions(),
      )

    assertThat(services.monotonicTicker).isSameInstanceAs(platformTicker)
  }

  @Test
  fun `servicesOf reuses the clocks on the options`() {
    val epochClock = mock<EpochClock>()
    val ticker = mock<MonotonicTicker>()
    val options =
      object : BugTrackOptions() {
        override fun getEpochClock() = epochClock

        override fun getMonotonicTicker() = ticker
      }

    val services = LegacyOptionsBridge.servicesOf(options)

    assertThat(services.epochClock).isSameInstanceAs(epochClock)
    assertThat(services.monotonicTicker).isSameInstanceAs(ticker)
  }
}
