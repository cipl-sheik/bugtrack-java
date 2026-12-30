package com.ciplnew.bugtracking.compose.navigation3

import com.google.common.truth.Truth.assertThat
import java.lang.reflect.Modifier
import org.junit.Assert.assertThrows
import org.junit.Test

class BugTrackNavOptionsTest {

  @Test
  fun `captures up to five back stack entries by default`() {
    val options = BugTrackNavOptions()

    assertThat(options.maxCapturedBackStackEntries).isEqualTo(5)
  }

  @Test
  fun `accepts positive max captured backstack entries`() {
    val options = BugTrackNavOptions { maxCapturedBackStackEntries = 1 }

    assertThat(options.maxCapturedBackStackEntries).isEqualTo(1)
  }

  @Test
  fun `accepts zero max captured backstack entries`() {
    val options = BugTrackNavOptions { maxCapturedBackStackEntries = 0 }

    assertThat(options.maxCapturedBackStackEntries).isEqualTo(0)
  }

  @Test
  fun `accepts 25 max captured backstack entries`() {
    val options = BugTrackNavOptions { maxCapturedBackStackEntries = 25 }

    assertThat(options.maxCapturedBackStackEntries).isEqualTo(25)
  }

  @Test
  fun `captures at most 25 back stack entries when more are requested`() {
    val options = BugTrackNavOptions { maxCapturedBackStackEntries = 26 }

    assertThat(options.maxCapturedBackStackEntries).isEqualTo(25)
  }

  @Test
  fun `rejects negative max captured backstack entries`() {
    val exception =
      assertThrows(IllegalArgumentException::class.java) {
        BugTrackNavOptions { maxCapturedBackStackEntries = -1 }
      }

    assertThat(exception)
      .hasMessageThat()
      .isEqualTo("maxCapturedBackStackEntries must be non-negative, was -1")
  }

  @Test
  fun `equals follows value semantics`() {
    val options = BugTrackNavOptions()
    val structurallyEqual = BugTrackNavOptions()
    val structurallyDifferent = BugTrackNavOptions { captureBackStack = false }

    assertThat(options).isEqualTo(options)
    assertThat(options).isEqualTo(structurallyEqual)
    assertThat(options).isNotEqualTo(structurallyDifferent)
    assertThat(options).isNotEqualTo(null)
    assertThat(options).isNotEqualTo("options")
  }

  @Test
  fun `equals includes every property`() {
    val base = BugTrackNavOptions()
    val instanceFields =
      BugTrackNavOptions::class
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
    val first = BugTrackNavOptions()
    val second = BugTrackNavOptions()

    assertThat(first).isEqualTo(second)
    assertThat(first.hashCode()).isEqualTo(second.hashCode())
  }

  @Test
  fun `hash code includes every property`() {
    val base = BugTrackNavOptions()
    val instanceFields =
      BugTrackNavOptions::class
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
  fun `toString includes every property`() {
    val options = BugTrackNavOptions()
    val instanceFields =
      BugTrackNavOptions::class
        .java
        .declaredFields
        .filterNot { Modifier.isStatic(it.modifiers) }
        .associate { field ->
          field.isAccessible = true
          field.name to field.get(options)
        }

    instanceFields.forEach { (name, value) ->
      assertThat(options.toString()).contains("$name=$value")
    }
  }

  @Test
  fun `toString changes when any property changes`() {
    val base = BugTrackNavOptions()

    propertyMutators.forEach { (_, mutate) ->
      assertThat(mutate(base).toString()).isNotEqualTo(base.toString())
    }
  }

  private companion object {
    val propertyMutators =
      mapOf<String, (BugTrackNavOptions) -> BugTrackNavOptions>(
        "enableNavigationBreadcrumbs" to
          { options ->
            BugTrackNavOptions {
              enableNavigationBreadcrumbs = !options.enableNavigationBreadcrumbs
              enableNavigationTransactions = options.enableNavigationTransactions
              captureBackStack = options.captureBackStack
              maxCapturedBackStackEntries = options.maxCapturedBackStackEntries
            }
          },
        "enableNavigationTransactions" to
          { options ->
            BugTrackNavOptions {
              enableNavigationBreadcrumbs = options.enableNavigationBreadcrumbs
              enableNavigationTransactions = !options.enableNavigationTransactions
              captureBackStack = options.captureBackStack
              maxCapturedBackStackEntries = options.maxCapturedBackStackEntries
            }
          },
        "captureBackStack" to
          { options ->
            BugTrackNavOptions {
              enableNavigationBreadcrumbs = options.enableNavigationBreadcrumbs
              enableNavigationTransactions = options.enableNavigationTransactions
              captureBackStack = !options.captureBackStack
              maxCapturedBackStackEntries = options.maxCapturedBackStackEntries
            }
          },
        "maxCapturedBackStackEntries" to
          { options ->
            BugTrackNavOptions {
              enableNavigationBreadcrumbs = options.enableNavigationBreadcrumbs
              enableNavigationTransactions = options.enableNavigationTransactions
              captureBackStack = options.captureBackStack
              maxCapturedBackStackEntries = options.maxCapturedBackStackEntries + 1
            }
          },
      )
  }
}
