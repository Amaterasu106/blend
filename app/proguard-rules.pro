# Nudge Edge — R8 / ProGuard rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep Compose View / Service entry points intact
-keep class com.nudge.edge.MainActivity { *; }
-keep class com.nudge.edge.service.NudgeOverlayService { *; }
-keep class com.nudge.edge.service.EdgeLockAccessibilityService { *; }
-keep class com.nudge.edge.service.BootReceiver { *; }
-keep class com.nudge.edge.ai.ProcessTextActivity { *; }

# Keep DataStore protobuf internals safe
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# Strip verbose debug logs in release
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
