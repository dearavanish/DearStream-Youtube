# Keep RootEncoder JNI / MediaCodec / serialization classes
-keep class com.pedro.** { *; }
-keep class com.deardecoder.decoderstream.model.** { *; }
-keepattributes *Annotation*, InnerClasses
-dontwarn org.bouncycastle.**
-dontwarn io.ktor.**
