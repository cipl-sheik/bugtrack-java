package com.ciplnew.bugtracking.apollo5

import com.apollographql.apollo.api.ExecutionContext

internal data class BugTrackApollo5OperationContext(
  val operationId: String,
  val operationName: String,
  val operationType: String,
  val variables: String?,
) : ExecutionContext.Element {
  override val key: ExecutionContext.Key<*>
    get() = Key

  companion object Key : ExecutionContext.Key<BugTrackApollo5OperationContext>
}
