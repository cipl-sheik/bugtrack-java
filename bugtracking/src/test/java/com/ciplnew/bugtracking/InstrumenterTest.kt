package com.ciplnew.bugtracking

import kotlin.test.Test
import kotlin.test.assertEquals

class InstrumenterTest {
  @Test
  fun `can create from otel string`() {
    val instrumenter = Instrumenter.valueOf("OTEL")
    assertEquals(instrumenter, Instrumenter.OTEL)
  }

  @Test
  fun `can create from bugtracking string`() {
    val instrumenter = Instrumenter.valueOf("BUGTRACK")
    assertEquals(instrumenter, Instrumenter.BUGTRACK)
  }
}
