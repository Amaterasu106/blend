# BLEND — R8 / ProGuard rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep Compose View / Service entry points intact
-keep class com.blend.app.MainActivity { *; }
-keep class com.blend.app.service.BlendOverlayService { *; }
-keep class com.blend.app.service.EdgeLockAccessibilityService { *; }
-keep class com.blend.app.service.BootReceiver { *; }
-keep class com.blend.app.ai.ProcessTextActivity { *; }

# Keep DataStore protobuf internals safe
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# Strip verbose debug logs in release
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
