# Supabase Kotlin SDK 3.x + Ktor + Kotlinx Serialization consumer rules
-keep class io.github.jan.supabase.** { *; }
-keepattributes *Annotation*, Signature
-keepclassmembers class * {
    @kotlinx.serialization.* <fields>;
}
