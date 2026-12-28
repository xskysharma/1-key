# Keep JNI entrypoints and Kotlinx Serialization models intact under R8
-keep class com.onewave.onekey.bridge.OneKeyNative { *; }
-keep class com.onewave.onekey.bridge.** { *; }
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
