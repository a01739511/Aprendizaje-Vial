#import "GodotRuntimeBridge.h"

// The Android host registers its protocol adapter through GodotPlugin. iOS
// implements the same seam in GodotProtocolBridge.gd, so there are no native
// Apple embedded plugins to initialize from this template hook.
void godot_apple_embedded_plugins_initialize(void) {}
void godot_apple_embedded_plugins_deinitialize(void) {}

extern "C" bool SDL_IsIPad(void) {
	return UIDevice.currentDevice.userInterfaceIdiom == UIUserInterfaceIdiomPad;
}

extern "C" bool SDL_IsAppleTV(void) {
	return UIDevice.currentDevice.userInterfaceIdiom == UIUserInterfaceIdiomTV;
}
