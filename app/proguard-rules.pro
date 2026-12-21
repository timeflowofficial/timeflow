# TIMEFLOW R8 / ProGuard Rules
-keep class io.github.jan.supabase.** { *; }
-keep class io.ktor.** { *; }
-keep class com.timeflow.domain.model.** { *; }
-keep class com.timeflow.core.sync.**Dto { *; }
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keepclassmembers class * {
    @kotlinx.serialization.* <fields>;
}
-dontwarn java.lang.management.**
-dontwarn org.slf4j.**
