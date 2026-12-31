# Preserve ML/runtime metadata and reflective plugin adapters used by export backends.
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class com.pixelforge.engine.** { *; }
-dontwarn org.jetbrains.annotations.**
