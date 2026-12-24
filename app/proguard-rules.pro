# ONNX Runtime (JNI & reflection)
-keep class ai.onnxruntime.** { *; }

# Tesseract4Android & Leptonica (JNI & reflection)
-keep class com.googlecode.tesseract.** { *; }
-keep class com.googlecode.leptonica.** { *; }

# PDFBox-Android (font/cmap loaders & optional desktop refs)
-keep class com.tom_roush.pdfbox.** { *; }
-keep class com.tom_roush.fontbox.** { *; }
-keep class com.tom_roush.harmony.** { *; }
-dontwarn org.bouncycastle.**
-dontwarn org.apache.commons.**
-dontwarn javax.imageio.**
-dontwarn java.awt.**
-dontwarn org.w3c.dom.**
-dontwarn com.gemalto.jp2.**

# Kotlinx Serialization (models persisted in HistoryStore & DataStore)
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.harakattashkeel.app.model.**$$serializer { *; }
-keepclassmembers class com.harakattashkeel.app.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.harakattashkeel.app.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.harakattashkeel.app.model.** { *; }

# OkHttp optional TLS providers
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
