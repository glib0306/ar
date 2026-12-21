# R8 rules for the release build. Room, WorkManager, CameraX and ARCore bring their own rules.

# Readable stack traces in crash reports.
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod

# TensorFlow Lite: the native interpreter calls back into these classes over JNI.
-keep class org.tensorflow.lite.** { *; }
-dontwarn org.tensorflow.lite.gpu.**

# OpenCV comes as a plain jar without rules; its native library binds to these classes by name.
-keep class org.opencv.** { *; }

# ARCore session classes are also reached from its native code.
-keep class com.google.ar.core.** { *; }

# ZXing is pure Java and used directly; nothing is reflective, but keep it whole for stable QR output.
-keep class com.google.zxing.** { *; }
