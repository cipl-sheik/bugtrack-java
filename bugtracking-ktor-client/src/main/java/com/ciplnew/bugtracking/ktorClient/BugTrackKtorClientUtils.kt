package com.ciplnew.bugtracking.ktorClient

import io.ktor.client.request.HttpRequest
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.Headers
import io.ktor.http.contentLength
import io.ktor.util.toMap
import com.ciplnew.bugtracking.Breadcrumb
import com.ciplnew.bugtracking.Hint
import com.ciplnew.bugtracking.IScopes
import com.ciplnew.bugtracking.BugTrackDate
import com.ciplnew.bugtracking.BugTrackEvent
import com.ciplnew.bugtracking.SpanDataConvention
import com.ciplnew.bugtracking.TypeCheckHint
import com.ciplnew.bugtracking.exception.ExceptionMechanismException
import com.ciplnew.bugtracking.exception.BugTrackHttpClientException
import com.ciplnew.bugtracking.protocol.Mechanism
import com.ciplnew.bugtracking.util.CookieUtils
import com.ciplnew.bugtracking.util.HttpUtils
import com.ciplnew.bugtracking.util.UrlUtils
import java.util.concurrent.TimeUnit

internal object BugTrackKtorClientUtils {
  internal suspend fun captureClientError(
    scopes: IScopes,
    request: HttpRequest,
    response: HttpResponse,
  ) {
    val urlDetails = UrlUtils.parse(request.url.toString(), scopes.options.dataCollectionResolver)

    val mechanism = Mechanism().apply { type = "BugTrackKtorClientPlugin" }
    val exception =
      BugTrackHttpClientException("HTTP Client Error with status code: ${response.status.value}")
    val mechanismException =
      ExceptionMechanismException(mechanism, exception, Thread.currentThread(), true)
    val event = BugTrackEvent(mechanismException)

    val bugtrackingRequest =
      com.ciplnew.bugtracking.protocol.Request().apply {
        urlDetails.applyToRequest(this)
        cookies = CookieUtils.filterCookies(request.headers["Cookie"], scopes.options)
        method = request.method.value
        headers = getRequestHeaders(scopes, request.headers)
        bodySize = request.content.contentLength
      }

    val bugtrackingResponse =
      com.ciplnew.bugtracking.protocol.Response().apply {
        cookies = CookieUtils.filterSetCookie(response.headers["Set-Cookie"], scopes.options)
        headers = getResponseHeaders(scopes, response.headers)
        statusCode = response.status.value
        try {
          bodySize = response.bodyAsBytes().size.toLong()
        } catch (_: Throwable) {}
      }

    event.request = bugtrackingRequest
    event.contexts.setResponse(bugtrackingResponse)

    val hint =
      Hint().also {
        it.set(TypeCheckHint.KTOR_CLIENT_REQUEST, request)
        it.set(TypeCheckHint.KTOR_CLIENT_RESPONSE, response)
      }

    scopes.captureEvent(event, hint)
  }

  private fun getRequestHeaders(scopes: IScopes, headers: Headers): MutableMap<String, String>? {
    if (scopes.options.dataCollectionResolver.isDataCollectionConfigured) {
      val requestHeaders =
        headers.toMap().mapValues { (_, values) -> values.joinToString(",") }.toMutableMap()
      return HttpUtils.filterHeaders(
          requestHeaders,
          scopes.options.dataCollectionResolver.httpRequestHeaders,
        )
        .toMutableMap()
    }
    return getHeaders(scopes, headers)
  }

  private fun getResponseHeaders(scopes: IScopes, headers: Headers): MutableMap<String, String>? {
    if (scopes.options.dataCollectionResolver.isDataCollectionConfigured) {
      val responseHeaders =
        headers.toMap().mapValues { (_, values) -> values.joinToString(",") }.toMutableMap()
      return HttpUtils.filterHeaders(
          responseHeaders,
          scopes.options.dataCollectionResolver.httpResponseHeaders,
        )
        .toMutableMap()
    }
    return getHeaders(scopes, headers)
  }

  @Suppress("DEPRECATION")
  private fun getHeaders(scopes: IScopes, headers: Headers): MutableMap<String, String>? {
    // Headers are only sent if isSendDefaultPii is enabled due to PII
    if (!scopes.options.isSendDefaultPii) {
      return null
    }

    val res = mutableMapOf<String, String>()
    headers.toMap().forEach { (key, values) ->
      if (!HttpUtils.containsSensitiveHeader(key)) {
        res[key] = values.joinToString(",")
      }
    }
    return res
  }

  internal fun addBreadcrumb(
    scopes: IScopes,
    request: HttpRequest,
    response: HttpResponse,
    startTimestamp: BugTrackDate?,
    endTimestamp: BugTrackDate?,
  ) {
    val breadcrumb =
      Breadcrumb.http(
        request.url.toString(),
        request.method.value,
        response.status.value,
        scopes.options.dataCollectionResolver,
      )
    breadcrumb.setData(
      SpanDataConvention.HTTP_RESPONSE_CONTENT_LENGTH_KEY,
      response.contentLength(),
    )
    // Session Replay reads these as epoch milliseconds for its rrweb network spans.
    if (startTimestamp != null) {
      breadcrumb.setData(
        SpanDataConvention.HTTP_START_TIMESTAMP,
        TimeUnit.NANOSECONDS.toMillis(startTimestamp.nanoTimestamp()),
      )
    }
    if (endTimestamp != null) {
      breadcrumb.setData(
        SpanDataConvention.HTTP_END_TIMESTAMP,
        TimeUnit.NANOSECONDS.toMillis(endTimestamp.nanoTimestamp()),
      )
    }

    val hint =
      Hint().also {
        it.set(TypeCheckHint.KTOR_CLIENT_REQUEST, request)
        it.set(TypeCheckHint.KTOR_CLIENT_RESPONSE, response)
      }

    scopes.addBreadcrumb(breadcrumb, hint)
  }
}
