# R8 rules for the minified builds (release and staging).
#
# Compose runtime/ui/text and kotlinx.serialization ship consumer rules for their own classes.
# These rules keep the app's own generated kotlinx.serialization serializers and companions,
# which the library looks up for @Serializable models and enums, and the Compose runtime
# annotations that the compiler emits on @Composable declarations.

# kotlinx.serialization keeps the generated serializer classes and the serializer() factory on
# each @Serializable companion. Without this, reading a settings or usage-history file can find
# no serializer argument or fail to resolve the generated class by name.
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations, AnnotationDefault, InnerClasses, Signature

-keep,includedescriptorclasses class com.vijayabaskar.nlauncher.**$$serializer { *; }
-keepclassmembers class com.vijayabaskar.nlauncher.** {
    *** Companion;
}
-keepclasseswithmembers class com.vijayabaskar.nlauncher.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers @kotlinx.serialization.Serializable class com.vijayabaskar.nlauncher.** {
    *** Companion;
    static ** INSTANCE;
    public static final **[] $VALUES;
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.vijayabaskar.nlauncher.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Compose runtime and compiler-generated code: retain @Composable/@Stable metadata and the
# reflection targets Compose uses for stability checks and preview/tooling annotations. The
# Compose consumer rules already handle most of this; keeping the annotations makes the app's
# generated lambda and state classes safe under aggressive R8 optimization.
-keepattributes *Annotation*
-keep class androidx.compose.runtime.** { *; }
-dontwarn androidx.compose.**

# The reflection in SystemActions targets a hidden framework class (StatusBarManager), which is
# not obfuscated; no app class needs keeping for it.
-dontwarn android.app.StatusBarManager
