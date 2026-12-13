# Trace — R8 rules.
# Shrink only: keep class and method names so crash reports stay readable.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable,*Annotation*
# Settings and history are saved by enum name.
-keepclassmembers enum com.lahcen.trace.** { *; }
