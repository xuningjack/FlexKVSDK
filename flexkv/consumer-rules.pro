# FlexKVSDK Consumer ProGuard / R8 Rules
# Copyright (c) 2026 Jack (xuningjack@126.com)

# Keep FastKV internal engine classes
-keep class io.fastkv.** { *; }

# Keep Jetpack App Startup Initializer & IPC ContentProvider
-keep class com.jack.flexkv.init.FlexKvInitializer { *; }
-keep class com.jack.flexkv.ipc.KvIpcProvider { *; }

# Keep kotlinx.serialization serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.jack.flexkv.**$$serializer { *; }
-keepclassmembers class com.jack.flexkv.** {
    *** Companion;
}
-keepclasseswithmembers class com.jack.flexkv.** {
    kotlinx.serialization.KSerializer serializer(...);
}
