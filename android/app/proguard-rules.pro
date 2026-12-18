# Keep Shizuku API & Binder/reflection targets (e.g. Shizuku.newProcess)
-keep class rikka.shizuku.** { *; }
-keep interface rikka.shizuku.** { *; }
-keep class moe.shizuku.** { *; }
-keep interface moe.shizuku.** { *; }

# Keep HyperIsland kit models used for Xiaomi HyperOS notification metadata serialization
-keep class io.github.d4viddf.hyperisland_kit.** { *; }

# Keep Kotlin metadata / coroutines / Compose stability annotations cleanly
-keepattributes Signature, InnerClasses, EnclosingMethod, RuntimeVisibleAnnotations, AnnotationDefault
