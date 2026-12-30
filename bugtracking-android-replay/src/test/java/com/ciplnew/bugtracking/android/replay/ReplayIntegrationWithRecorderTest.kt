package com.ciplnew.bugtracking.android.replay

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Bitmap.CompressFormat.JPEG
import android.graphics.Bitmap.Config.ARGB_8888
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ciplnew.bugtracking.IScopes
import com.ciplnew.bugtracking.BugTrackOptions
import com.ciplnew.bugtracking.BugTrackReplayEvent.ReplayType
import com.ciplnew.bugtracking.android.replay.ReplayIntegrationWithRecorderTest.LifecycleState.CLOSED
import com.ciplnew.bugtracking.android.replay.ReplayIntegrationWithRecorderTest.LifecycleState.INITALIZED
import com.ciplnew.bugtracking.android.replay.ReplayIntegrationWithRecorderTest.LifecycleState.PAUSED
import com.ciplnew.bugtracking.android.replay.ReplayIntegrationWithRecorderTest.LifecycleState.RESUMED
import com.ciplnew.bugtracking.android.replay.ReplayIntegrationWithRecorderTest.LifecycleState.STARTED
import com.ciplnew.bugtracking.android.replay.ReplayIntegrationWithRecorderTest.LifecycleState.STOPPED
import com.ciplnew.bugtracking.android.replay.util.ReplayShadowMediaCodec
import com.ciplnew.bugtracking.rrweb.RRWebMetaEvent
import com.ciplnew.bugtracking.rrweb.RRWebVideoEvent
import com.ciplnew.bugtracking.time.EpochClock
import com.ciplnew.bugtracking.time.MonotonicTicker
import com.ciplnew.bugtracking.time.TestMonotonicTicker
import com.ciplnew.bugtracking.time.Timestamp
import com.ciplnew.bugtracking.util.thread.NoOpThreadChecker
import java.io.File
import java.util.concurrent.TimeUnit.MILLISECONDS
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.test.BeforeTest
import kotlin.test.assertEquals
import org.awaitility.kotlin.await
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.check
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [30], shadows = [ReplayShadowMediaCodec::class])
class ReplayIntegrationWithRecorderTest {
  @get:Rule val tmpDir = TemporaryFolder()

  internal class Fixture {
    val ticker = TestMonotonicTicker()
    val options =
      object : BugTrackOptions() {
          override fun getMonotonicTicker(): MonotonicTicker = ticker
        }
        .apply { threadChecker = NoOpThreadChecker.getInstance() }
    val scopes = mock<IScopes>()

    fun getSut(
      context: Context,
      recorder: Recorder,
      epochClock: EpochClock? = null,
    ): ReplayIntegration =
      ReplayIntegration(
        context,
        epochClock,
        recorderProvider = { recorder },
        replayCacheProvider = null,
        mainLooperHandler =
          mock {
            doAnswer {
                (it.arguments[0] as Runnable).run()
                true
              }
              .whenever(mock)
              .post(any())
          },
      )
  }

  private val fixture = Fixture()
  private lateinit var context: Context

  @BeforeTest
  fun `set up`() {
    ReplayShadowMediaCodec.framesToEncode = 5
    context = ApplicationProvider.getApplicationContext()
  }

  @Test
  fun `works with different recorder`() {
    val captured = AtomicBoolean(false)
    whenever(fixture.scopes.captureReplay(any(), anyOrNull())).then { captured.set(true) }
    var now = System.currentTimeMillis()
    val epochClock = EpochClock { Timestamp.ofEpochNanos(MILLISECONDS.toNanos(now)) }

    fixture.options.sessionReplay.isTrackConfiguration = false
    fixture.options.sessionReplay.sessionSampleRate = 1.0
    fixture.options.cacheDirPath = tmpDir.newFolder().absolutePath

    val replay: ReplayIntegration
    val recorder =
      object : Recorder {
        var state: LifecycleState = INITALIZED

        override fun start() {
          state = STARTED
        }

        override fun onConfigurationChanged(config: ScreenshotRecorderConfig) {
          // no-op
        }

        override fun resume() {
          state = RESUMED
        }

        override fun pause() {
          state = PAUSED
        }

        override fun reset() {
          state = STOPPED
        }

        override fun stop() {
          state = STOPPED
        }

        override fun close() {
          state = CLOSED
        }
      }

    replay = fixture.getSut(context, recorder, epochClock)
    replay.register(fixture.scopes, fixture.options)

    assertEquals(INITALIZED, recorder.state)

    replay.start()

    // have to access 'replayCacheDir' after calling replay.start(), BUT can already be accessed
    // inside recorder.start()
    val screenshot = File(replay.replayCacheDir, "1.jpg").also { it.createNewFile() }

    screenshot.outputStream().use {
      Bitmap.createBitmap(1, 1, ARGB_8888).compress(JPEG, 80, it)
      it.flush()
    }

    replay.onWindowSizeChanged(640, 480)
    assertEquals(STARTED, recorder.state)

    replay.pause()
    assertEquals(PAUSED, recorder.state)

    replay.resume()
    assertEquals(RESUMED, recorder.state)

    // this should be ignored, as no manual onConfigurationChanged was called so far
    replay.onScreenshotRecorded(screenshot, frameTimestamp = 1)

    replay.stop()
    assertEquals(STOPPED, recorder.state)

    // start again and capture some frames
    replay.start()

    // E.g. Flutter will trigger onConfigurationChanged
    val flutterConfig = ScreenshotRecorderConfig(100, 200, 1f, 1f, 1, 20_000)
    replay.onConfigurationChanged(flutterConfig)

    // a whole segment later, so the frame closes it
    now += fixture.options.sessionReplay.sessionSegmentDuration
    fixture.ticker.advance(fixture.options.sessionReplay.sessionSegmentDuration, MILLISECONDS)
    replay.onScreenshotRecorded(screenshot, frameTimestamp = 1)

    // verify
    await.untilTrue(captured)

    verify(fixture.scopes)
      .captureReplay(
        check {
          assertEquals(replay.replayId, it.replayId)
          assertEquals(ReplayType.SESSION, it.replayType)
          assertEquals("mp4", it.videoFile?.extension)
          assertEquals("replay_${replay.replayId}", it.videoFile?.parentFile?.name)
        },
        check {
          val metaEvents = it.replayRecording?.payload?.filterIsInstance<RRWebMetaEvent>()
          assertEquals(flutterConfig.recordingHeight, metaEvents?.first()?.height)
          assertEquals(flutterConfig.recordingWidth, metaEvents?.first()?.width)

          val videoEvents = it.replayRecording?.payload?.filterIsInstance<RRWebVideoEvent>()
          assertEquals(flutterConfig.recordingHeight, videoEvents?.first()?.height)
          assertEquals(flutterConfig.recordingWidth, videoEvents?.first()?.width)
          assertEquals(5000, videoEvents?.first()?.durationMs)
          assertEquals(5, videoEvents?.first()?.frameCount)
          assertEquals(1, videoEvents?.first()?.frameRate)
          assertEquals(0, videoEvents?.first()?.segmentId)
        },
      )

    replay.close()
    assertEquals(CLOSED, recorder.state)
  }

  enum class LifecycleState {
    INITALIZED,
    STARTED,
    RESUMED,
    PAUSED,
    STOPPED,
    CLOSED,
  }
}
