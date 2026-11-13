# Godot resolves Android engine classes and methods from native code, which R8
# cannot see when it removes members or rewrites JNI method descriptors. Keep
# the engine's Java API intact while R8 continues optimizing the application.
-keep class org.godotengine.godot.** { *; }

# Godot invokes these methods from GDScript through its runtime plugin registry.
# R8 cannot see those reflective calls, so the callbacks must retain their names.
-keepclassmembers class * {
    @org.godotengine.godot.plugin.UsedByGodot <methods>;
}
