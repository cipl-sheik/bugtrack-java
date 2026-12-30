package com.ciplnew.bugtracking

import java.math.BigDecimal
import java.math.BigInteger
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.test.Test
import kotlin.test.assertEquals

class BugTrackAttributeTypeTest {

  @Test
  fun `inferFrom returns BOOLEAN for Boolean`() {
    assertEquals(BugTrackAttributeType.BOOLEAN, BugTrackAttributeType.inferFrom(true))
    assertEquals(BugTrackAttributeType.BOOLEAN, BugTrackAttributeType.inferFrom(false))
  }

  @Test
  fun `inferFrom returns INTEGER for Integer`() {
    assertEquals(BugTrackAttributeType.INTEGER, BugTrackAttributeType.inferFrom(42))
  }

  @Test
  fun `inferFrom returns INTEGER for Long`() {
    assertEquals(BugTrackAttributeType.INTEGER, BugTrackAttributeType.inferFrom(42L))
  }

  @Test
  fun `inferFrom returns INTEGER for Short`() {
    assertEquals(BugTrackAttributeType.INTEGER, BugTrackAttributeType.inferFrom(42.toShort()))
  }

  @Test
  fun `inferFrom returns INTEGER for Byte`() {
    assertEquals(BugTrackAttributeType.INTEGER, BugTrackAttributeType.inferFrom(42.toByte()))
  }

  @Test
  fun `inferFrom returns INTEGER for BigInteger`() {
    assertEquals(BugTrackAttributeType.INTEGER, BugTrackAttributeType.inferFrom(BigInteger.valueOf(42)))
  }

  @Test
  fun `inferFrom returns INTEGER for AtomicInteger`() {
    assertEquals(BugTrackAttributeType.INTEGER, BugTrackAttributeType.inferFrom(AtomicInteger(42)))
  }

  @Test
  fun `inferFrom returns INTEGER for AtomicLong`() {
    assertEquals(BugTrackAttributeType.INTEGER, BugTrackAttributeType.inferFrom(AtomicLong(42)))
  }

  @Test
  fun `inferFrom returns DOUBLE for Double`() {
    assertEquals(BugTrackAttributeType.DOUBLE, BugTrackAttributeType.inferFrom(3.14))
  }

  @Test
  fun `inferFrom returns DOUBLE for Float`() {
    assertEquals(BugTrackAttributeType.DOUBLE, BugTrackAttributeType.inferFrom(3.14f))
  }

  @Test
  fun `inferFrom returns DOUBLE for BigDecimal`() {
    assertEquals(
      BugTrackAttributeType.DOUBLE,
      BugTrackAttributeType.inferFrom(BigDecimal.valueOf(3.14)),
    )
  }

  @Test
  fun `inferFrom returns STRING for String`() {
    assertEquals(BugTrackAttributeType.STRING, BugTrackAttributeType.inferFrom("hello"))
  }

  @Test
  fun `inferFrom returns STRING for null`() {
    assertEquals(BugTrackAttributeType.STRING, BugTrackAttributeType.inferFrom(null))
  }

  @Test
  fun `inferFrom returns ARRAY for List of Strings`() {
    assertEquals(BugTrackAttributeType.ARRAY, BugTrackAttributeType.inferFrom(listOf("a", "b")))
  }

  @Test
  fun `inferFrom returns ARRAY for List of Integers`() {
    assertEquals(BugTrackAttributeType.ARRAY, BugTrackAttributeType.inferFrom(listOf(1, 2, 3)))
  }

  @Test
  fun `inferFrom returns ARRAY for Set of Booleans`() {
    assertEquals(BugTrackAttributeType.ARRAY, BugTrackAttributeType.inferFrom(setOf(true, false)))
  }

  @Test
  fun `inferFrom returns ARRAY for String array`() {
    assertEquals(BugTrackAttributeType.ARRAY, BugTrackAttributeType.inferFrom(arrayOf("a", "b")))
  }

  @Test
  fun `inferFrom returns ARRAY for int array`() {
    assertEquals(BugTrackAttributeType.ARRAY, BugTrackAttributeType.inferFrom(intArrayOf(1, 2)))
  }

  @Test
  fun `inferFrom returns ARRAY for empty list`() {
    assertEquals(BugTrackAttributeType.ARRAY, BugTrackAttributeType.inferFrom(emptyList<String>()))
  }

  @Test
  fun `inferFrom returns ARRAY for mixed-type list`() {
    assertEquals(BugTrackAttributeType.ARRAY, BugTrackAttributeType.inferFrom(listOf("a", 1, true)))
  }

  @Test
  fun `arrayAttribute factory accepts Object array`() {
    val attr = BugTrackAttribute.arrayAttribute("key", arrayOf("a", "b"))
    assertEquals("key", attr.name)
    assertEquals(BugTrackAttributeType.ARRAY, attr.type)
  }
}
