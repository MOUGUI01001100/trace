# Trace — R8 rules.
# Shrink only: keep class and method names so crash reports stay readable.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable,*Annotation*
# Settings and history are saved by enum name.
-keepclassmembers enum com.lahcen.trace.** { *; }

# Picture similarity (MediaPipe Tasks): native code calls into these classes by name.
-keep class com.google.mediapipe.** { *; }
-keep class com.google.protobuf.** { *; }
-dontwarn com.google.mediapipe.**
-dontwarn com.google.protobuf.**
-dontwarn javax.lang.model.**
-dontwarn com.google.auto.value.**
