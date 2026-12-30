package com.ciplnew.bugtracking

import java.net.URL
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull

class RequestDetailsResolverTest {
  @Test
  fun `When options doesn't have a valid DSN, it throws InvalidDsnException`() {
    assertFailsWith<IllegalArgumentException> { RequestDetailsResolver(BugTrackOptions()).resolve() }
  }

  @Test
  fun `When options doesn't have a well formed DSN-URL, it throws IllegalArgumentException`() {
    val options = BugTrackOptions().apply { dsn = "ttps://key@bugtracking.io/proj" }
    assertFailsWith<IllegalArgumentException> { RequestDetailsResolver(options).resolve() }
  }

  @Test
  fun `When options is set correctly, RequestDetails is created`() {
    val options = BugTrackOptions().apply { dsn = "https://key@bugtracking.io/proj" }
    val requestDetails = RequestDetailsResolver(options).resolve()
    assertNotNull(requestDetails)
  }

  @Test
  fun `resolves envelope url`() {
    val options = BugTrackOptions().apply { dsn = "https://key@bugtracking.io/proj" }
    val requestDetails = RequestDetailsResolver(options).resolve()
    assertEquals(URL("https://bugtracking.io/api/proj/envelope/"), requestDetails.url)
  }

  @Test
  fun `resolves common headers`() {
    val options =
      BugTrackOptions().apply {
        dsn = "https://key@bugtracking.io/proj"
        bugtrackingClientName = "custom-client"
      }
    val requestDetails = RequestDetailsResolver(options).resolve()
    assertEquals("custom-client", requestDetails.headers["User-Agent"])
    assertEquals(
      "BugTrack bugtracking_version=7,bugtracking_client=custom-client,bugtracking_key=key",
      requestDetails.headers["X-BugTrack-Auth"],
    )
  }
}
