package com.ciplnew.bugtracking.apollo4

import com.apollographql.apollo.ApolloClient
import com.ciplnew.bugtracking.IScopes
import com.ciplnew.bugtracking.ScopesAdapter
import com.ciplnew.bugtracking.BugTrackOptions.DEFAULT_PROPAGATION_TARGETS
import com.ciplnew.bugtracking.apollo4.BugTrackApollo4HttpInterceptor.Companion.DEFAULT_CAPTURE_FAILED_REQUESTS

@JvmOverloads
fun ApolloClient.Builder.bugtrackingTracing(
  scopes: IScopes = ScopesAdapter.getInstance(),
  captureFailedRequests: Boolean = DEFAULT_CAPTURE_FAILED_REQUESTS,
  failedRequestTargets: List<String> = listOf(DEFAULT_PROPAGATION_TARGETS),
  beforeSpan: BugTrackApollo4HttpInterceptor.BeforeSpanCallback? = null,
): ApolloClient.Builder {
  addInterceptor(BugTrackApollo4Interceptor(scopes))
  addHttpInterceptor(
    BugTrackApollo4HttpInterceptor(
      scopes = scopes,
      captureFailedRequests = captureFailedRequests,
      failedRequestTargets = failedRequestTargets,
      beforeSpan = beforeSpan,
    ),
  )
  return this
}

fun ApolloClient.Builder.bugtrackingTracing(
  captureFailedRequests: Boolean = DEFAULT_CAPTURE_FAILED_REQUESTS,
  failedRequestTargets: List<String> = listOf(DEFAULT_PROPAGATION_TARGETS),
  beforeSpan: BugTrackApollo4HttpInterceptor.BeforeSpanCallback? = null,
): ApolloClient.Builder =
  bugtrackingTracing(
    scopes = ScopesAdapter.getInstance(),
    captureFailedRequests = captureFailedRequests,
    failedRequestTargets = failedRequestTargets,
    beforeSpan = beforeSpan,
  )
