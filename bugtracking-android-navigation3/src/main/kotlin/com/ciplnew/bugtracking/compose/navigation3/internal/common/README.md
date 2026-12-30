# `com.ciplnew.bugtracking.compose.navigation3.internal.common`

Package contains code that can be used by any other `com.ciplnew.bugtracking.compose.navigation3` package (except for `.contract`, which shouldn't
depend on any other package).

## Dependencies

This package may depend only on the `contract` package among `com.ciplnew.bugtracking.compose.navigation3` packages. As `backstack.kotlinx` depends on it,
it may ***not*** depend on Android, AndroidX, or kotlinx.serialization.
