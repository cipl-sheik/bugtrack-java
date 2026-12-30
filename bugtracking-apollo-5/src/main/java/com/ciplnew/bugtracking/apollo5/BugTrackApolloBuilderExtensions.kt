package com.ciplnew.bugtracking.apollo5

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.interceptor.ApolloInterceptor
import com.ciplnew.bugtracking.IScopes
import com.ciplnew.bugtracking.ScopesAdapter
import com.ciplnew.bugtracking.BugTrackOptions.DEFAULT_PROPAGATION_TARGETS
import com.ciplnew.bugtracking.apollo5.BugTrackApollo5HttpInterceptor.Companion.DEFAULT_CAPTURE_FAILED_REQUESTS

@JvmOverloads
fun ApolloClient.Builder.bugtrackingTracing(
  scopes: IScopes = ScopesAdapter.getInstance(),
  captureFailedRequests: Boolean = DEFAULT_CAPTURE_FAILED_REQUESTS,
  failedRequestTargets: List<String> = listOf(DEFAULT_PROPAGATION_TARGETS),
  beforeSpan: BugTrackApollo5HttpInterceptor.BeforeSpanCallback? = null,
): ApolloClient.Builder {
  addInterceptor(BugTrackApollo5Interceptor(scopes), ApolloInterceptor.InsertionPoint.BeforeCache)
  addHttpInterceptor(
    BugTrackApollo5HttpInterceptor(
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
  beforeSpan: BugTrackApollo5HttpInterceptor.BeforeSpanCallback? = null,
): ApolloClient.Builder =
  bugtrackingTracing(
    scopes = ScopesAdapter.getInstance(),
    captureFailedRequests = captureFailedRequests,
    failedRequestTargets = failedRequestTargets,
    beforeSpan = beforeSpan,
  )
