# NoxVision R8 rules. Libraries that ship their own consumer rules (Room, Billing, Play
# services, kotlinx.serialization, Navigation, Compose) need nothing here.

# Keep line numbers for readable crash reports; hide original source file names.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# LibVLC: native code calls back into these classes via JNI (events, vout, media).
-keep class org.videolan.libvlc.** { *; }
-keep class org.videolan.medialibrary.** { *; }

# LiteRT / TensorFlow Lite: JNI entry points and delegates looked up by name.
-keep class org.tensorflow.lite.** { *; }
-keep class com.google.ai.edge.litert.** { *; }
-dontwarn org.tensorflow.lite.**

# PDFBox (shot-log PDF export): loads fonts, glyph lists and filters reflectively.
-keep class com.tom_roush.pdfbox.** { *; }
-keep class com.tom_roush.fontbox.** { *; }
-dontwarn com.tom_roush.**
-dontwarn com.gemalto.jp2.**
-dontwarn org.bouncycastle.**

# osmdroid: optional integrations it does not ship.
-dontwarn org.osmdroid.**
