# Preserve Kotlinx Serialization metadata and generated serializers under R8
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.kino.tv.core.network.**$$serializer { *; }
-keep,includedescriptorclasses class com.kino.tv.core.domain.**$$serializer { *; }
-keep,includedescriptorclasses class com.kino.tv.core.data.**$$serializer { *; }

-keepclassmembers class com.kino.tv.core.network.** {
    *** Companion;
}
-keepclassmembers class com.kino.tv.core.domain.** {
    *** Companion;
}
-keepclassmembers class com.kino.tv.core.data.** {
    *** Companion;
}

-keep @kotlinx.serialization.Serializable class com.kino.tv.** { *; }
-keepclassmembers class * implements kotlinx.serialization.KSerializer {
    public static final ** INSTANCE;
}
