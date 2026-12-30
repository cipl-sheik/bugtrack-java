package com.ciplnew.bugtracking

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BugTrackValuesTest {
  @Test
  fun `constructor called with values`() {
    val values = listOf(1, 2)
    val sut = BugTrackValues<Int>(values)

    assertEquals(values, sut.values)
  }

  @Test
  fun `constructor called with null`() {
    val sut = BugTrackValues<Any>(null)
    assertTrue(sut.values.isEmpty())
  }

  @Test
  fun `when constructor receives immutable list as an argument, its still possible to add more fingerprints to the event`() {
    val values = listOf(1, 2)
    val sut = BugTrackValues(values)
    sut.values += 3
    assertEquals(listOf(1, 2, 3), sut.values)
  }
}
