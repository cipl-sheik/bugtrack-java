package com.ciplnew.bugtracking.ktorClient

import io.ktor.client.HttpClient
import io.ktor.client.plugins.api.*
import io.ktor.client.plugins.api.ClientPlugin
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.util.*
import io.ktor.util.pipeline.*
import io.ktor.util.reflect.TypeInfo
import com.ciplnew.bugtracking.BaggageHeader
import com.ciplnew.bugtracking.BuildConfig
import com.ciplnew.bugtracking.DataCategory
import com.ciplnew.bugtracking.HttpStatusCodeRange
import com.ciplnew.bugtracking.IScopes
import com.ciplnew.bugtracking.ISpan
import com.ciplnew.bugtracking.ScopesAdapter
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.BugTrackDate
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage
import com.ciplnew.bugtracking.BugTrackLevel
import com.ciplnew.bugtracking.BugTrackOptions
import com.ciplnew.bugtracking.SpanStatus
import com.ciplnew.bugtracking.clientreport.DiscardReason
import com.ciplnew.bugtracking.kotlin.BugTrackContext
import com.ciplnew.bugtracking.util.ExceptionUtils
import com.ciplnew.bugtracking.util.IntegrationUtils.addIntegrationToSdkVersion
import com.ciplnew.bugtracking.util.Platform
import com.ciplnew.bugtracking.util.PropagationTargetsUtils
import com.ciplnew.bugtracking.util.SpanUtils
import com.ciplnew.bugtracking.util.TracingUtils
import com.ciplnew.bugtracking.util.UrlUtils
import kotlinx.coroutines.withContext

/** Configuration for the BugTrack Ktor client plugin. */
public class BugTrackKtorClientPluginConfig {
  /** The [IScopes] instance to use. Defaults to [ScopesAdapter.getInstance]. */
  public var scopes: IScopes = ScopesAdapter.getInstance()

  /** Callback to customize or drop spans before they are created. Return null to drop the span. */
  public var beforeSpan: BeforeSpanCallback? = null

  /** Whether to capture HTTP client errors as BugTrack events. Defaults to true. */
  public var captureFailedRequests: Boolean = true

  /**
   * The HTTP status code ranges that should be considered as failed requests. Defaults to 500-599
   * (server errors).
   */
  public var failedRequestStatusCodes: List<HttpStatusCodeRange> =
    listOf(HttpStatusCodeRange(HttpStatusCodeRange.DEFAULT_MIN, HttpStatusCodeRange.DEFAULT_MAX))

  /**
   * The list of targets (URLs) for which failed requests should be captured. Supports regex
   * patterns. Defaults to capture all requests.
   */
  public var failedRequestTargets: List<String> = listOf(BugTrackOptions.DEFAULT_PROPAGATION_TARGETS)

  /** Callback interface for customizing spans before they are created. */
  public fun interface BeforeSpanCallback {
    /**
     * Customize or drop a span before it's created.
     *
     * @param span The span to customize
     * @param request The HTTP request being executed
     * @return The customized span, or null to drop the span
     */
    public fun execute(span: ISpan, request: HttpRequest): ISpan?
  }

  /**
   * Forcefully use the passed in scope instead of relying on the one injected by [BugTrackContext].
   * Used for testing.
   */
  internal var forceScopes: Boolean = false
}

internal const val BUGTRACK_KTOR_CLIENT_PLUGIN_KEY = "BugTrackKtorClientPlugin"
internal const val TRACE_ORIGIN = "auto.http.ktor-client"

/**
 * BugTrack plugin for Ktor HTTP client that provides automatic instrumentation for HTTP requests,
 * including error capturing, request/response breadcrumbs, and distributed tracing.
 */
public val BugTrackKtorClientPlugin: ClientPlugin<BugTrackKtorClientPluginConfig> =
  createClientPlugin(BUGTRACK_KTOR_CLIENT_PLUGIN_KEY, ::BugTrackKtorClientPluginConfig) {
    // Init
    BugTrackIntegrationPackageStorage.getInstance()
      .addPackage("maven:io.github.cipl-sheik:bugtracking-ktor-client", BuildConfig.VERSION_NAME)
    addIntegrationToSdkVersion("KtorClient")

    // Options
    val scopes = pluginConfig.scopes
    val beforeSpan = pluginConfig.beforeSpan
    val captureFailedRequests = pluginConfig.captureFailedRequests
    val failedRequestStatusCodes = pluginConfig.failedRequestStatusCodes
    val failedRequestTargets = pluginConfig.failedRequestTargets
    val forceScopes = pluginConfig.forceScopes

    // Attributes
    // Request start time for breadcrumbs
    val requestStartTimestampKey =
      AttributeKey<BugTrackDate>(
        "BugTrackRequestStartTimestamp",
        TypeInfo(BugTrackDate::class, null),
      )
    // Span associated with the request
    val requestSpanKey = AttributeKey<ISpan>("BugTrackRequestSpan", TypeInfo(ISpan::class, null))

    onRequest { request, _ ->
      val effectiveScopes = if (forceScopes) scopes else BugTrack.getCurrentScopes()
      request.attributes.put(
        requestStartTimestampKey,
        effectiveScopes.options.dateProvider.now(),
      )

      val parentSpan: ISpan? =
        if (forceScopes) scopes.getSpan()
        else if (Platform.isAndroid()) effectiveScopes.transaction else effectiveScopes.span

      val spanOp = "http.client"
      val rawUrl = request.url.buildString()
      val urlDetails = UrlUtils.parse(rawUrl, effectiveScopes.options.dataCollectionResolver)
      val spanDescription = "${request.method.value.toString()} ${urlDetails.urlOrFallback}"
      val span: ISpan? = parentSpan?.startChild(spanOp, spanDescription)
      if (span != null) {
        span.spanContext.origin = TRACE_ORIGIN
        request.attributes.put(requestSpanKey, span)
      }

      if (
        !SpanUtils.isIgnored(
          effectiveScopes.options.getIgnoredSpanOrigins(),
          TRACE_ORIGIN,
        )
      ) {
        TracingUtils.traceIfAllowed(
            effectiveScopes,
            rawUrl,
            request.headers.getAll(BaggageHeader.BAGGAGE_HEADER),
            span,
          )
          ?.let { tracingHeaders ->
            request.headers[tracingHeaders.bugtrackTraceHeader.name] =
              tracingHeaders.bugtrackTraceHeader.value
            tracingHeaders.baggageHeader?.let {
              request.headers.remove(BaggageHeader.BAGGAGE_HEADER)
              request.headers[it.name] = it.value
            }
            tracingHeaders.w3cTraceparentHeader?.let { request.headers[it.name] = it.value }
          }
      }
    }

    client.requestPipeline.intercept(HttpRequestPipeline.Before) {
      try {
        proceed()
      } catch (t: Throwable) {
        context.attributes.getOrNull(requestSpanKey)?.apply {
          throwable = t
          status = SpanStatus.INTERNAL_ERROR
          finish()
        }
        throw t
      }
    }

    onResponse { response ->
      val request = response.request
      val startTimestamp = response.call.attributes.getOrNull(requestStartTimestampKey)
      val endTimestamp =
        (if (forceScopes) scopes else BugTrack.getCurrentScopes()).options.dateProvider.now()

      if (
        captureFailedRequests &&
          failedRequestStatusCodes.any { it.isInRange(response.status.value) } &&
          PropagationTargetsUtils.contain(failedRequestTargets, request.url.toString())
      ) {
        BugTrackKtorClientUtils.captureClientError(
          if (forceScopes) scopes else BugTrack.getCurrentScopes(),
          request,
          response,
        )
      }

      BugTrackKtorClientUtils.addBreadcrumb(
        if (forceScopes) scopes else BugTrack.getCurrentScopes(),
        request,
        response,
        startTimestamp,
        endTimestamp,
      )

      response.call.attributes.getOrNull(requestSpanKey)?.let { span ->
        var result: ISpan? = span

        if (beforeSpan != null) {
          val wasSampled = span.isSampled == true
          result =
            try {
              beforeSpan.execute(span, request)
            } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
              ExceptionUtils.rethrowIfFatal(e)
              span.spanContext.sampled = false
              if (wasSampled) {
                (if (forceScopes) scopes else BugTrack.getCurrentScopes())
                  .options
                  .clientReportRecorder
                  .recordLostEvent(DiscardReason.CALLBACK_ERROR, DataCategory.Span)
              }
              (if (forceScopes) scopes else BugTrack.getCurrentScopes())
                .options
                .logger
                .log(
                  BugTrackLevel.ERROR,
                  "The beforeSpan callback threw an exception in BugTrackKtorClientPlugin. Dropping span.",
                  e,
                )
              null
            }
        }

        if (result == null) {
          // span is dropped
          span.spanContext.sampled = false
        }

        val spanStatus = SpanStatus.fromHttpStatusCode(response.status.value)
        span.finish(spanStatus, endTimestamp)
      }
    }

    on(BugTrackKtorClientPluginContextHook(scopes)) { block -> block() }
  }

/**
 * Context hook to manage scopes during request handling. Forks the current scope and uses
 * [BugTrackContext] to ensure that the whole pipeline runs within the correct scopes.
 */
public open class BugTrackKtorClientPluginContextHook(protected val scopes: IScopes) :
  ClientHook<suspend (suspend () -> Unit) -> Unit> {
  private val phase = PipelinePhase("BugTrackKtorClientPluginContext")

  override fun install(client: HttpClient, handler: suspend (suspend () -> Unit) -> Unit) {
    client.requestPipeline.insertPhaseBefore(HttpRequestPipeline.Before, phase)
    client.requestPipeline.intercept(phase) {
      val scopes =
        this@BugTrackKtorClientPluginContextHook.scopes.forkedCurrentScope(
          BUGTRACK_KTOR_CLIENT_PLUGIN_KEY,
        )
      withContext(BugTrackContext(scopes)) { proceed() }
    }
  }
}
