# Keep kotlinx.serialization classes
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.dombagaming.grammargenius.data.**$$serializer { *; }
-keepclassmembers class com.dombagaming.grammargenius.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.dombagaming.grammargenius.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
