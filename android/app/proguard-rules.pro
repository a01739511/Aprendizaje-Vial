# Godot resolves Android engine classes and methods from native code, which R8
# cannot see when it removes members or rewrites JNI method descriptors. Keep
# the engine's Java API intact while R8 continues optimizing the application.
-keep class org.godotengine.godot.** { *; }
