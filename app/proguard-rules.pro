# ProGuard rules for ROVELA (com.silentdt.rovela)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

# Preserve kotlinx.serialization generated serializers for versioned backup models
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class * {
    public static kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.silentdt.rovela.data.backup.**$$serializer { *; }
-keepclassmembers class com.silentdt.rovela.data.backup.** {
    *** Companion;
}
