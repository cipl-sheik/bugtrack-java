package com.ciplnew.bugtracking.android.core

import android.webkit.WebView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.google.common.truth.Truth.assertThat
import com.ciplnew.bugtracking.ILogger
import com.ciplnew.bugtracking.OptionsContainer
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage
import com.ciplnew.bugtracking.BugTrackLevel
import com.ciplnew.bugtracking.util.LoadClass
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFailsWith
import org.junit.runner.RunWith
import org.mockito.MockedStatic
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class BugTrackWebViewTracingAdapterTest {

  private class RecordingLogger : ILogger {
    val messages = mutableListOf<String>()

    override fun log(level: BugTrackLevel, message: String, vararg args: Any?) {
      messages.add(message)
    }

    override fun log(level: BugTrackLevel, message: String, throwable: Throwable?) {
      messages.add(message)
    }

    override fun log(
      level: BugTrackLevel,
      throwable: Throwable?,
      message: String,
      vararg args: Any?,
    ) {
      messages.add(message)
    }

    override fun isEnabled(level: BugTrackLevel?): Boolean = true
  }

  private lateinit var webView: WebView
  private lateinit var webViewCompat: MockedStatic<WebViewCompat>
  private lateinit var webViewFeature: MockedStatic<WebViewFeature>
  private val installedOrigins = mutableListOf<Set<String>>()
  private var installFailure: Throwable? = null

  @BeforeTest
  fun setUp() {
    webView = WebView(ApplicationProvider.getApplicationContext())
    webViewFeature = mockStatic(WebViewFeature::class.java)
    webViewFeature
      .`when`<Boolean> { WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT) }
      .thenReturn(true)
    webViewCompat = mockStatic(WebViewCompat::class.java)
    webViewCompat
      .`when`<ScriptHandler> { WebViewCompat.addDocumentStartJavaScript(eq(webView), any(), any()) }
      .thenAnswer { invocation ->
        installFailure?.let { throw it }
        installedOrigins.add(invocation.getArgument(2))
        mock<ScriptHandler>()
      }
  }

  @AfterTest
  fun tearDown() {
    webViewCompat.close()
    webViewFeature.close()
    BugTrack.close()
  }

  private fun initBugTrack(allowedHosts: List<String> = listOf("example.com")) {
    BugTrack.init(OptionsContainer.create(BugTrackAndroidOptions::class.java)) {
      it.dsn = "https://key@bugtracking.io/123"
      it.webViewTracing.allowedHosts = allowedHosts
    }
  }

  @Test
  fun `refreshes the trace for the hosts in the options and loads the url`() {
    initBugTrack()

    BugTrackWebViewTracingAdapter.loadUrl(webView, "https://example.com")
    BugTrackWebViewTracingAdapter.loadUrl(webView, "https://example.com/next")

    assertThat(installedOrigins).hasSize(2)
    assertThat(installedOrigins.last())
      .containsExactly("https://example.com", "https://*.example.com")
    assertThat(shadowOf(webView).lastLoadedUrl).isEqualTo("https://example.com/next")
  }

  @Test
  fun `passes the headers through`() {
    initBugTrack()

    BugTrackWebViewTracingAdapter.loadUrl(webView, "https://example.com", mapOf("a" to "b"))

    assertThat(installedOrigins).hasSize(1)
    assertThat(shadowOf(webView).lastLoadedUrl).isEqualTo("https://example.com")
    assertThat(shadowOf(webView).lastAdditionalHttpHeaders).containsExactly("a", "b")
  }

  @Test
  fun `keeps the hosts the app passed explicitly`() {
    initBugTrack(allowedHosts = listOf("example.com", "other.com"))
    assertThat(BugTrackWebViewTracing.addTracePropagation(webView, "docs.example.com")).isTrue()

    BugTrackWebViewTracingAdapter.loadUrl(webView, "https://docs.example.com")

    assertThat(installedOrigins.last())
      .containsExactly("https://docs.example.com", "https://*.docs.example.com")
  }

  @Test
  fun `uses the options again after the app connects the WebView from the options`() {
    initBugTrack()
    BugTrackWebViewTracing.addTracePropagation(webView, "docs.example.com")
    BugTrackWebViewTracing.addTracePropagation(webView)

    BugTrackWebViewTracingAdapter.loadUrl(webView, "https://example.com")

    assertThat(installedOrigins.last())
      .containsExactly("https://example.com", "https://*.example.com")
  }

  @Test
  fun `without hosts only loads the url and keeps a script the app installed`() {
    initBugTrack(allowedHosts = emptyList())
    val handler = mock<ScriptHandler>()
    webView.setTag(R.id.bugtracking_webview_trace_propagation, handler)

    BugTrackWebViewTracingAdapter.loadUrl(webView, "https://example.com")

    assertThat(installedOrigins).isEmpty()
    verify(handler, never()).remove()
    assertThat(shadowOf(webView).lastLoadedUrl).isEqualTo("https://example.com")
  }

  @Test
  fun `does not refresh for urls that are not http`() {
    initBugTrack()

    BugTrackWebViewTracingAdapter.loadUrl(webView, "javascript:void(0)")
    BugTrackWebViewTracingAdapter.loadUrl(webView, "about:blank")
    BugTrackWebViewTracingAdapter.loadUrl(webView, null)

    assertThat(installedOrigins).isEmpty()
  }

  @Test
  fun `loads the url when the refresh fails`() {
    initBugTrack()
    installFailure = IllegalStateException("WebView destroyed")

    BugTrackWebViewTracingAdapter.loadUrl(webView, "https://example.com")

    assertThat(shadowOf(webView).lastLoadedUrl).isEqualTo("https://example.com")
  }

  @Test
  fun `rethrows fatal errors from the refresh`() {
    initBugTrack()
    installFailure = OutOfMemoryError()

    assertFailsWith<OutOfMemoryError> {
      BugTrackWebViewTracingAdapter.loadUrl(webView, "https://example.com")
    }
  }

  @Test
  fun `loads the url when the refresh hits a LinkageError`() {
    initBugTrack()
    mockStatic(BugTrackWebViewTracing::class.java).use { tracing ->
      tracing
        .`when`<Boolean> { BugTrackWebViewTracing.refreshTracePropagation(any<WebView>()) }
        .thenThrow(NoClassDefFoundError("androidx/webkit/WebViewCompat"))

      BugTrackWebViewTracingAdapter.loadUrl(webView, "https://example.com")
    }

    assertThat(shadowOf(webView).lastLoadedUrl).isEqualTo("https://example.com")
  }

  @Test
  fun `does not record manual adoption`() {
    BugTrackIntegrationPackageStorage.getInstance().clearStorage()
    initBugTrack()

    BugTrackWebViewTracingAdapter.loadUrl(webView, "https://example.com")

    assertThat(installedOrigins).hasSize(1)
    assertThat(BugTrackIntegrationPackageStorage.getInstance().integrations)
      .doesNotContain("WebViewTracePropagation")
  }

  @Test
  fun `warns about a missing androidx webkit only once`() {
    val logger = RecordingLogger()
    BugTrack.init(OptionsContainer.create(BugTrackAndroidOptions::class.java)) {
      it.dsn = "https://key@bugtracking.io/123"
      it.isDebug = true
      it.setLogger(logger)
      it.webViewTracing.allowedHosts = listOf("example.com")
    }
    BugTrackWebViewTracing.resetMissingWebkitWarning()
    val loadClass = mock<LoadClass>()
    whenever(loadClass.isClassAvailable(any(), any<com.ciplnew.bugtracking.BugTrackOptions>())).thenReturn(false)

    repeat(3) { BugTrackWebViewTracing.refreshTracePropagation(webView, loadClass) }

    assertThat(logger.messages.filter { it.contains("requires the androidx.webkit") }).hasSize(1)
  }

  @Test
  fun `does not refresh off the WebView's thread`() {
    initBugTrack()
    var refreshed: Boolean? = null

    val thread = Thread { refreshed = BugTrackWebViewTracing.refreshTracePropagation(webView) }
    thread.start()
    thread.join()

    assertThat(refreshed).isFalse()
    assertThat(installedOrigins).isEmpty()
  }
}
