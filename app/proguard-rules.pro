# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.solomus.app.**$$serializer { *; }
-keepclassmembers class com.solomus.app.** { *** Companion; }
-keepclasseswithmembers class com.solomus.app.** { kotlinx.serialization.KSerializer serializer(...); }
# Workers instanciados por reflexão
-keep class * extends androidx.work.ListenableWorker { <init>(...); }
