package com.ciplnew.bugtracking.compose.navigation3

import com.google.common.truth.Truth.assertThat
import java.lang.reflect.Modifier
import org.junit.Test

class BugTrackBackStackEntryTest {

  @Test
  fun `equals follows value semantics`() {
    val entry = BugTrackBackStackEntry("profile", mapOf("userId" to "123"))
    val structurallyEqual = BugTrackBackStackEntry("profile", mapOf("userId" to "123"))
    val structurallyDifferent = BugTrackBackStackEntry("settings")

    assertThat(entry).isEqualTo(entry)
    assertThat(entry).isEqualTo(structurallyEqual)
    assertThat(entry).isNotEqualTo(structurallyDifferent)
    assertThat(entry).isNotEqualTo(null)
    assertThat(entry).isNotEqualTo("profile")
  }

  @Test
  fun `equals includes every property`() {
    val base = BugTrackBackStackEntry("profile", mapOf("userId" to "123"))
    val instanceFields =
      BugTrackBackStackEntry::class
        .java
        .declaredFields
        .filterNot { Modifier.isStatic(it.modifiers) }
        .map { it.name }

    assertThat(propertyMutators.keys).containsExactlyElementsIn(instanceFields)

    propertyMutators.forEach { (propertyName, mutate) ->
      val changed = mutate(base)

      assertThat(changed).isNotEqualTo(base)
      assertThat(propertyName).isIn(instanceFields)
    }
  }

  @Test
  fun `equal instances share the same hash code`() {
    val first = BugTrackBackStackEntry("profile", mapOf("userId" to "123"))
    val second = BugTrackBackStackEntry("profile", mapOf("userId" to "123"))

    assertThat(first).isEqualTo(second)
    assertThat(first.hashCode()).isEqualTo(second.hashCode())
  }

  @Test
  fun `hash code includes every property`() {
    val base = BugTrackBackStackEntry("profile", mapOf("userId" to "123"))
    val instanceFields =
      BugTrackBackStackEntry::class
        .java
        .declaredFields
        .filterNot { Modifier.isStatic(it.modifiers) }
        .map { it.name }

    assertThat(propertyMutators.keys).containsExactlyElementsIn(instanceFields)

    propertyMutators.forEach { (propertyName, mutate) ->
      val changed = mutate(base)

      assertThat(changed.hashCode()).isNotEqualTo(base.hashCode())
      assertThat(propertyName).isIn(instanceFields)
    }
  }

  @Test
  fun `toString includes the name but redacts arguments`() {
    val info = BugTrackBackStackEntry("profile", mapOf("userId" to "123"))

    assertThat(info.toString()).isEqualTo("BugTrackBackStackEntry(name=profile)")
    assertThat(info.toString()).doesNotContain("userId")
    assertThat(info.toString()).doesNotContain("123")
  }

  private companion object {
    val propertyMutators =
      mapOf<String, (BugTrackBackStackEntry) -> BugTrackBackStackEntry>(
        "name" to { entry -> BugTrackBackStackEntry("settings", entry.arguments) },
        "arguments" to
          { entry ->
            BugTrackBackStackEntry(entry.name, mapOf("userId" to "456"))
          },
      )
  }
}
