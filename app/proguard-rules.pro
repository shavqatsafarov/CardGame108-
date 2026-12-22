# Keep kotlinx.serialization classes
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.card108.**$$serializer { *; }
-keepclassmembers class com.card108.** { *** Companion; }
-keepclasseswithmembers class com.card108.** { kotlinx.serialization.KSerializer serializer(...); }
