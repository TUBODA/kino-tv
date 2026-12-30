-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keep class com.kino.tv.core.network.model.** { *; }
-keepclassmembers class * implements kotlinx.serialization.KSerializer {
    public static final ** INSTANCE;
}
