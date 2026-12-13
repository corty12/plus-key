# Plus Key ProGuard / R8 Rules
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep Conscrypt TLS 1.3 classes loaded reflectively by libadb-android
-keep class org.conscrypt.** { *; }
-dontwarn org.conscrypt.**

# Keep libadb-android & native SPAKE2 JNI classes
-keep class io.github.muntashirakon.adb.** { *; }
-keep class io.github.muntashirakon.crypto.** { *; }
-dontwarn io.github.muntashirakon.adb.**

# BouncyCastle certificate generation used during one-time wireless ADB pairing
-dontwarn org.bouncycastle.**
