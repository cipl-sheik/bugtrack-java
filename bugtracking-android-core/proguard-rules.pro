##---------------Begin: proguard configuration for android-core  ----------

##---------------Begin: proguard configuration for androidx.core  ----------
-keepnames class androidx.core.app.FrameMetricsAggregator
-keepnames interface androidx.core.view.ScrollingView
##---------------End: proguard configuration for androidx.core  ----------

##---------------Begin: proguard configuration for androidx.lifecycle  ----------
-keepnames class androidx.lifecycle.ProcessLifecycleOwner
##---------------End: proguard configuration for androidx.lifecycle  ----------

# To mitigate the issue on R8 site (https://issuetracker.google.com/issues/235733922)
# which comes through AGP 7.3.0-betaX and 7.4.0-alphaX
-keepclassmembers enum com.ciplnew.bugtracking.** { *; }

# To filter out com.ciplnew.bugtracking frames from stacktraces
-keeppackagenames com.ciplnew.bugtracking.**

# don't warn jetbrains annotations
-dontwarn org.jetbrains.annotations.**
# don't warn about missing classes, as we are checking for their presence at runtime
-dontwarn com.ciplnew.bugtracking.android.timber.BugTrackTimberIntegration
-dontwarn com.ciplnew.bugtracking.android.fragment.FragmentLifecycleIntegration
-dontwarn com.ciplnew.bugtracking.compose.gestures.ComposeGestureTargetLocator
-dontwarn com.ciplnew.bugtracking.compose.viewhierarchy.ComposeViewHierarchyExporter

# androidx.activity is a compileOnly dependency, used by the user feedback screenshot picker
# its presence is checked at runtime before use
-dontwarn androidx.activity.ComponentActivity
-dontwarn androidx.activity.result.**

# androidx.webkit is a compileOnly dependency, used by WebView trace propagation
# its presence is checked at runtime before use
-dontwarn androidx.webkit.**
# keep the name of the class the presence check looks up, so it still finds it in minified apps
-keepnames class androidx.webkit.ScriptHandler

# AnrWarningResult was added in API 37 and is only used on API 37+, so apps that compile
# against an older compileSdk don't have it in their android.jar
-dontwarn android.app.AnrWarningResult

# To ensure that stack traces is unambiguous
# https://developer.android.com/studio/build/shrink-code#decode-stack-trace
-keepattributes LineNumberTable,SourceFile

# Preserve distinct runtime identities for custom Throwables. R8 horizontal class merging can
# otherwise merge unrelated exception classes, causing the runtime type and retraced frames to
# disagree. Unused Throwables may still be removed, and retained Throwables may still be obfuscated.
-keep,allowshrinking,allowobfuscation class * extends java.lang.Throwable

# BugTrackClient logs the processor's class name when it throws
-keepnames class com.ciplnew.bugtracking.android.core.ScreenshotEventProcessor
-keepnames class com.ciplnew.bugtracking.android.core.ViewHierarchyEventProcessor

# Keep any custom option classes like BugTrackAndroidOptions, as they're loaded via reflection
# Also keep method names, as they're e.g. used by native via JNI calls
-keep class * extends com.ciplnew.bugtracking.BugTrackOptions { *; }

-keepnames class com.ciplnew.bugtracking.android.core.ApplicationNotResponding
-keepnames class com.ciplnew.bugtracking.android.core.NonFatalAnr


##---------------End: proguard configuration for android-core  ----------

##---------------Begin: proguard configuration for bugtracking-apollo-3  ----------

# don't warn about missing classes, as it depends on the bugtracking-apollo-3 jar dependency.
-dontwarn com.ciplnew.bugtracking.apollo3.BugTrackApollo3ClientException

# we don't want this class to be obfuscated, otherwise issue's titles are obfuscated as well.
-keep class com.ciplnew.bugtracking.apollo3.BugTrackApollo3ClientException { <init>(...); }

##---------------End: proguard configuration for bugtracking-apollo-3  ----------

##---------------Begin: proguard configuration for bugtracking-okhttp  ----------

# we don't want this class to be obfuscated, otherwise issue's titles are obfuscated as well.
-keepnames class com.ciplnew.bugtracking.exception.BugTrackHttpClientException

##---------------End: proguard configuration for bugtracking-okhttp  ----------

##---------------Begin: proguard configuration for bugtracking-android-replay  ----------
-dontwarn com.ciplnew.bugtracking.android.replay.ReplayIntegration
-dontwarn com.ciplnew.bugtracking.android.replay.DefaultReplayBreadcrumbConverter
-dontwarn com.ciplnew.bugtracking.android.replay.util.MaskRenderer
-dontwarn com.ciplnew.bugtracking.android.replay.util.ViewsKt
-dontwarn com.ciplnew.bugtracking.android.replay.viewhierarchy.ViewHierarchyNode$Companion
-dontwarn com.ciplnew.bugtracking.android.replay.viewhierarchy.ViewHierarchyNode
-keepnames class com.ciplnew.bugtracking.android.replay.ReplayIntegration
##---------------End: proguard configuration for bugtracking-android-replay  ----------

##---------------Begin: proguard configuration for bugtracking-android-distribution  ----------
-dontwarn com.ciplnew.bugtracking.android.distribution.DistributionIntegration
-keepnames class com.ciplnew.bugtracking.android.distribution.DistributionIntegration
##---------------End: proguard configuration for bugtracking-android-distribution  ----------

##---------------Begin: proguard configuration for bugtracking-spotlight  ----------
-dontwarn com.ciplnew.bugtracking.spotlight.SpotlightIntegration
-keepnames class com.ciplnew.bugtracking.spotlight.SpotlightIntegration
##---------------End: proguard configuration for bugtracking-spotlight  ----------
