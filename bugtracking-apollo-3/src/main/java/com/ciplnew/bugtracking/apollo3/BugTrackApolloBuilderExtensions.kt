package com.ciplnew.bugtracking.apollo3

import com.apollographql.apollo3.ApolloClient
import com.ciplnew.bugtracking.IScopes
import com.ciplnew.bugtracking.ScopesAdapter
import com.ciplnew.bugtracking.BugTrackOptions.DEFAULT_PROPAGATION_TARGETS
import com.ciplnew.bugtracking.apollo3.BugTrackApollo3HttpInterceptor.Companion.DEFAULT_CAPTURE_FAILED_REQUESTS

@JvmOverloads
fun ApolloClient.Builder.bugtrackingTracing(
  scopes: IScopes = ScopesAdapter.getInstance(),
  captureFailedRequests: Boolean = DEFAULT_CAPTURE_FAILED_REQUESTS,
  failedRequestTargets: List<String> = listOf(DEFAULT_PROPAGATION_TARGETS),
  beforeSpan: BugTrackApollo3HttpInterceptor.BeforeSpanCallback? = null,
): ApolloClient.Builder {
  addInterceptor(BugTrackApollo3Interceptor(scopes))
  addHttpInterceptor(
    BugTrackApollo3HttpInterceptor(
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
  beforeSpan: BugTrackApollo3HttpInterceptor.BeforeSpanCallback? = null,
): ApolloClient.Builder =
  bugtrackingTracing(
    scopes = ScopesAdapter.getInstance(),
    captureFailedRequests = captureFailedRequests,
    failedRequestTargets = failedRequestTargets,
    beforeSpan = beforeSpan,
  )
