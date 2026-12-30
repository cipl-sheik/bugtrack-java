##---------------Begin: proguard configuration for bugtracking-spotlight  ----------

# The SDK checks at runtime if this class is available via Class.forName
-keep class com.ciplnew.bugtracking.spotlight.SpotlightIntegration { <init>(...); }

# To ensure that stack traces is unambiguous
# https://developer.android.com/studio/build/shrink-code#decode-stack-trace
-keepattributes LineNumberTable,SourceFile

##---------------End: proguard configuration for bugtracking-spotlight  ----------
