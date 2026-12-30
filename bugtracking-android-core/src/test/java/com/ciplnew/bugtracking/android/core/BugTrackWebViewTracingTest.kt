package com.ciplnew.bugtracking.android.core

import android.os.Looper
import android.webkit.WebView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.google.common.truth.Truth.assertThat
import com.ciplnew.bugtracking.IScopes
import com.ciplnew.bugtracking.OptionsContainer
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage
import com.ciplnew.bugtracking.TransactionOptions
import com.ciplnew.bugtracking.util.LoadClass
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFailsWith
import org.junit.runner.RunWith
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class BugTrackWebViewTracingTest {

  private class FakeInstaller(
    var supported: Boolean = true,
    var installFailure: IllegalArgumentException? = null,
    var linkageError: LinkageError? = null,
    var removeFailure: Throwable? = null,
    var onInstall: (() -> Unit)? = null,
  ) : WebViewScriptInstaller {
    var removeCount = 0
    val installed = mutableListOf<Pair<String, Set<String>>>()

    override fun isDocumentStartScriptSupported(): Boolean = supported

    override fun removeInstalledScript(webView: WebView) {
      linkageError?.let { throw it }
      removeFailure?.let { throw it }
      removeCount++
    }

    override fun installScript(
      webView: WebView,
      script: String,
      allowedOriginRules: Set<String>,
    ): Boolean {
      installFailure?.let { throw it }
      onInstall?.invoke()
      installed.add(script to allowedOriginRules)
      return true
    }
  }

  private lateinit var webView: WebView
  private val installer = FakeInstaller()

  @BeforeTest
  fun setUp() {
    BugTrackIntegrationPackageStorage.getInstance().clearStorage()
    webView = WebView(ApplicationProvider.getApplicationContext())
  }

  @AfterTest
  fun tearDown() {
    BugTrack.close()
  }

  private fun initBugTrack(): IScopes {
    BugTrack.init {
      it.dsn = "https://key@bugtracking.io/123"
      it.release = "app@1.0"
      it.environment = "prod"
      it.tracesSampleRate = 1.0
    }
    return BugTrack.getCurrentScopes()
  }

  private fun add(
    allowedHosts: List<String> = listOf("example.com"),
    scopes: IScopes = BugTrack.getCurrentScopes(),
  ): Boolean = BugTrackWebViewTracing.install(webView, allowedHosts, scopes, installer)

  @Test
  fun `installs the current trace for the allowed hosts`() {
    val scopes = initBugTrack()

    assertThat(add()).isTrue()

    val (script, rules) = installer.installed.single()
    assertThat(script).contains(scopes.traceparent!!.value)
    assertThat(script).contains("bugtracking-release=app%401.0")
    assertThat(rules).containsExactly("https://example.com", "https://*.example.com")
  }

  @Test
  fun `does not propagate the root span name`() {
    initBugTrack()
    val transaction =
      BugTrack.startTransaction(
        "Checkout user@example.com",
        "ui.load",
        TransactionOptions().apply { isBindToScope = true },
      )

    assertThat(add()).isTrue()

    val (script, _) = installer.installed.single()
    assertThat(script).contains(transaction.toBugTrackTrace().value)
    assertThat(script).contains("bugtracking-sampled=true")
    assertThat(script).doesNotContain("bugtracking-transaction")
    transaction.finish()
  }

  @Test
  fun `removes the previous script before installing again`() {
    initBugTrack()

    assertThat(add()).isTrue()
    assertThat(add()).isTrue()

    assertThat(installer.removeCount).isEqualTo(2)
    assertThat(installer.installed).hasSize(2)
  }

  @Test
  fun `returns false and leaves no script when allowedHosts has no valid entry`() {
    initBugTrack()

    assertThat(add(listOf("  ", ""))).isFalse()

    assertThat(installer.removeCount).isEqualTo(1)
    assertThat(installer.installed).isEmpty()
  }

  @Test
  fun `returns false and leaves no script when document-start scripts are unsupported`() {
    initBugTrack()
    installer.supported = false

    assertThat(add()).isFalse()

    assertThat(installer.removeCount).isEqualTo(1)
    assertThat(installer.installed).isEmpty()
  }

  @Test
  fun `returns false and leaves no script when the SDK is not initialized`() {
    assertThat(add()).isFalse()

    assertThat(installer.removeCount).isEqualTo(1)
    assertThat(installer.installed).isEmpty()
  }

  @Test
  fun `a re-add after BugTrack close removes the previous script`() {
    initBugTrack()
    assertThat(add()).isTrue()
    BugTrack.close()

    assertThat(add()).isFalse()

    assertThat(installer.removeCount).isEqualTo(2)
    assertThat(installer.installed).hasSize(1)
  }

  @Test
  fun `treats a subdomain wildcard entry like the bare host`() {
    initBugTrack()

    assertThat(add(listOf("*.example.com"))).isTrue()

    val (_, rules) = installer.installed.single()
    assertThat(rules).containsExactly("https://example.com", "https://*.example.com")
  }

  @Test
  fun `off the WebView's thread returns false and removes the previous script on that thread`() {
    initBugTrack()
    assertThat(add()).isTrue()
    var result: Boolean? = null

    val thread = Thread { result = add() }
    thread.start()
    thread.join()

    assertThat(result).isFalse()
    assertThat(installer.removeCount).isEqualTo(1)
    shadowOf(Looper.getMainLooper()).idle()
    assertThat(installer.removeCount).isEqualTo(2)
    assertThat(installer.installed).hasSize(1)
  }

  @Test
  fun `the removal posted by an off-thread call does not crash when it fails`() {
    initBugTrack()
    assertThat(add()).isTrue()
    val thread = Thread { add() }
    thread.start()
    thread.join()

    // For example, the WebView was destroyed before the removal ran.
    installer.removeFailure = IllegalStateException("WebView destroyed")
    shadowOf(Looper.getMainLooper()).idle()

    assertThat(installer.removeCount).isEqualTo(1)
  }

  @Test
  fun `the removal posted by an off-thread call rethrows fatal errors`() {
    initBugTrack()
    assertThat(add()).isTrue()
    val thread = Thread { add() }
    thread.start()
    thread.join()

    installer.removeFailure = OutOfMemoryError()

    assertFailsWith<OutOfMemoryError> { shadowOf(Looper.getMainLooper()).idle() }
  }

  @Test
  fun `the removal posted by an off-thread call does not remove a newer script`() {
    initBugTrack()
    val thread = Thread { add() }
    thread.start()
    thread.join()

    assertThat(add()).isTrue()
    shadowOf(Looper.getMainLooper()).idle()

    assertThat(installer.removeCount).isEqualTo(1)
    assertThat(installer.installed).hasSize(1)
  }

  @Test
  fun `an off-thread call made while a script is installed does not remove it later`() {
    initBugTrack()
    installer.onInstall = {
      // Runs on the WebView's thread while it installs the script.
      val thread = Thread { add() }
      thread.start()
      thread.join()
    }

    assertThat(add()).isTrue()
    shadowOf(Looper.getMainLooper()).idle()

    assertThat(installer.removeCount).isEqualTo(1)
    assertThat(installer.installed).hasSize(1)
  }

  @Test
  fun `a call on another WebView does not cancel the removal posted for this one`() {
    initBugTrack()
    assertThat(add()).isTrue()
    val otherWebView = WebView(ApplicationProvider.getApplicationContext())
    val thread = Thread { add() }
    thread.start()
    thread.join()

    assertThat(
        BugTrackWebViewTracing.install(
          otherWebView,
          listOf("example.com"),
          BugTrack.getCurrentScopes(),
          installer,
        ),
      )
      .isTrue()
    shadowOf(Looper.getMainLooper()).idle()

    // One removal per on-thread call, plus the one posted for the first WebView.
    assertThat(installer.removeCount).isEqualTo(3)
  }

  @Test
  fun `returns false when androidx webkit is too old`() {
    initBugTrack()
    installer.linkageError = NoSuchMethodError("addDocumentStartJavaScript")

    assertThat(add()).isFalse()

    assertThat(installer.installed).isEmpty()
  }

  @Test
  fun `passes a non-default port through to the origin rules`() {
    initBugTrack()

    assertThat(add(listOf("example.com:8443"))).isTrue()

    val (_, rules) = installer.installed.single()
    assertThat(rules).containsExactly("https://example.com:8443", "https://*.example.com:8443")
  }

  @Test
  fun `returns false when the origin rules are rejected`() {
    initBugTrack()
    installer.installFailure = IllegalArgumentException("bad rule")

    assertThat(add(listOf("*"))).isFalse()
  }

  @Test
  fun `returns false when androidx webkit is not available and still records adoption`() {
    val scopes = initBugTrack()
    val loadClass = mock<LoadClass>()
    whenever(
        loadClass.isClassAvailable(
          eq(BugTrackWebViewTracing.SCRIPT_HANDLER_CLASS_NAME),
          any<com.ciplnew.bugtracking.BugTrackOptions>(),
        ),
      )
      .thenReturn(false)

    assertThat(
        BugTrackWebViewTracing.addTracePropagation(
          webView,
          listOf("example.com"),
          scopes,
          loadClass,
        ),
      )
      .isFalse()
    // The adoption marker is registered on use, even when nothing can be installed.
    assertThat(BugTrackIntegrationPackageStorage.getInstance().integrations)
      .contains("WebViewTracePropagation")
  }

  @Test
  fun `androidx installer stores the script handler and removes it on the next call`() {
    val handler = mock<ScriptHandler>()
    mockStatic(WebViewCompat::class.java).use { webViewCompat ->
      mockStatic(WebViewFeature::class.java).use { webViewFeature ->
        webViewFeature
          .`when`<Boolean> {
            WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
          }
          .thenReturn(true)
        webViewCompat
          .`when`<ScriptHandler> {
            WebViewCompat.addDocumentStartJavaScript(eq(webView), any(), any())
          }
          .thenReturn(handler)
        val androidxInstaller = AndroidxWebViewScriptInstaller()

        assertThat(androidxInstaller.isDocumentStartScriptSupported).isTrue()
        androidxInstaller.removeInstalledScript(webView)
        assertThat(androidxInstaller.installScript(webView, "script", setOf("https://example.com")))
          .isTrue()
        assertThat(webView.getTag(R.id.bugtracking_webview_trace_propagation)).isSameInstanceAs(handler)

        androidxInstaller.removeInstalledScript(webView)

        verify(handler, times(1)).remove()
        assertThat(webView.getTag(R.id.bugtracking_webview_trace_propagation)).isNull()
      }
    }
  }

  @Test
  fun `without hosts uses the allowed hosts from the options`() {
    BugTrack.init(OptionsContainer.create(BugTrackAndroidOptions::class.java)) {
      it.dsn = "https://key@bugtracking.io/123"
      it.webViewTracing.allowedHosts = listOf("example.com")
    }
    val origins = argumentCaptor<Set<String>>()
    mockStatic(WebViewCompat::class.java).use { webViewCompat ->
      mockStatic(WebViewFeature::class.java).use { webViewFeature ->
        webViewFeature
          .`when`<Boolean> {
            WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
          }
          .thenReturn(true)
        webViewCompat
          .`when`<ScriptHandler> {
            WebViewCompat.addDocumentStartJavaScript(eq(webView), any(), origins.capture())
          }
          .thenReturn(mock<ScriptHandler>())

        assertThat(BugTrackWebViewTracing.addTracePropagation(webView)).isTrue()
      }
    }

    assertThat(origins.firstValue).containsExactly("https://example.com", "https://*.example.com")
  }

  @Test
  fun `without hosts connects no page when the options have none`() {
    BugTrack.init(OptionsContainer.create(BugTrackAndroidOptions::class.java)) {
      it.dsn = "https://key@bugtracking.io/123"
      it.setTracePropagationTargets(listOf("example.com"))
    }

    assertThat(BugTrackWebViewTracing.addTracePropagation(webView)).isFalse()
    assertThat(webView.getTag(R.id.bugtracking_webview_trace_propagation)).isNull()
  }

  @Test
  fun `androidx installer clears the handler even when its removal throws`() {
    val handler = mock<ScriptHandler>()
    whenever(handler.remove()).thenThrow(IllegalStateException("WebView destroyed"))
    webView.setTag(R.id.bugtracking_webview_trace_propagation, handler)
    mockStatic(WebViewFeature::class.java).use { webViewFeature ->
      webViewFeature
        .`when`<Boolean> { WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT) }
        .thenReturn(true)
      val androidxInstaller = AndroidxWebViewScriptInstaller()

      assertFailsWith<IllegalStateException> { androidxInstaller.removeInstalledScript(webView) }
      assertThat(webView.getTag(R.id.bugtracking_webview_trace_propagation)).isNull()

      // The next call has nothing left to remove.
      androidxInstaller.removeInstalledScript(webView)
      verify(handler, times(1)).remove()
    }
  }

  @Test
  fun `androidx installer installs nothing when document-start scripts are unsupported`() {
    mockStatic(WebViewCompat::class.java).use { webViewCompat ->
      mockStatic(WebViewFeature::class.java).use { webViewFeature ->
        webViewFeature
          .`when`<Boolean> {
            WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
          }
          .thenReturn(false)

        val installed =
          AndroidxWebViewScriptInstaller()
            .installScript(webView, "script", setOf("https://example.com"))

        assertThat(installed).isFalse()
        webViewCompat.verifyNoInteractions()
        assertThat(webView.getTag(R.id.bugtracking_webview_trace_propagation)).isNull()
      }
    }
  }
}
