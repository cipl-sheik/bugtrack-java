##---------------Begin: proguard configuration for NDK outproc  ----------

# The Android SDK checks at runtime if this class is available via Class.forName
-keep class com.ciplnew.bugtracking.android.ndk.outproc.BugTrackNdkOutproc {
    public static void init(...);
    public static void close();
}

##---------------End: proguard configuration for NDK outproc  ----------
