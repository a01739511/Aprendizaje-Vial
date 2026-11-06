#!/bin/sh
set -eu

if [ -z "${SRCROOT:-}" ] || [ -z "${DERIVED_FILE_DIR:-}" ]; then
	printf '%s\n' "Godot setup must run from the iOS Xcode target." >&2
	exit 1
fi

repo_root=$(cd "${SRCROOT}/../.." && pwd)
runtime_dir="${DERIVED_FILE_DIR}/GodotRuntime"
template_zip="${GODOT_IOS_TEMPLATE_ZIP:-}"

if [ -z "$template_zip" ] || [ ! -f "$template_zip" ]; then
	default_template_zip="$HOME/Library/Application Support/Godot/export_templates/4.7.2.stable/ios.zip"
	local_template_zip="${repo_root}/ios/.build/Godot/ios.zip"
	if [ -f "$default_template_zip" ]; then
		template_zip="$default_template_zip"
	elif [ -f "$local_template_zip" ]; then
		template_zip="$local_template_zip"
	else
		cat >&2 <<'EOF'
Godot iOS 4.7.2 export templates are required to build this target.
Install the official templates in Godot's export template manager, or set
GODOT_IOS_TEMPLATE_ZIP to the ios.zip from the 4.7.2.stable template package.
EOF
		exit 1
	fi
fi

template_hash=$(shasum -a 256 "$template_zip" | awk '{print $1}')
expected_template_hash="fd3280d10dc75356dded006f6f8813f40a5aebd32d128592b781256d8ffbdff4"
if [ "$template_hash" != "$expected_template_hash" ]; then
	printf '%s\n' "Unexpected Godot iOS template hash: ${template_hash}" >&2
	printf '%s\n' "Expected the pinned Godot 4.7.2.stable iOS template." >&2
	exit 1
fi

case "${PLATFORM_NAME:-iphonesimulator}" in
	iphonesimulator)
		slice="ios-arm64_x86_64-simulator"
		simulator_arm64_library="${GODOT_IOS_SIMULATOR_ARM64_LIB:-${repo_root}/ios/.build/Godot/libgodot.ios.template_release.arm64.simulator.a}"
		if [ ! -s "$simulator_arm64_library" ]; then
			printf '%s\n' "Missing Godot arm64 Simulator slice: ${simulator_arm64_library}" >&2
			printf '%s\n' "Run ios/tools/build_godot_ios_simulator_arm64.sh once before building the iOS Simulator target." >&2
			exit 1
		fi
		if ! lipo "$simulator_arm64_library" -verify_arch arm64 >/dev/null 2>&1; then
			printf '%s\n' "The additional Godot Simulator library does not contain arm64." >&2
			exit 1
		fi
		simulator_arm64_hash=$(shasum -a 256 "$simulator_arm64_library" | awk '{print $1}')
		extra_stamp=":${simulator_arm64_hash}"
		;;
	iphoneos)
		slice="ios-arm64"
		extra_stamp=""
		;;
	*)
		printf '%s\n' "Unsupported Godot iOS platform: ${PLATFORM_NAME:-unset}" >&2
		exit 1
		;;
esac

mkdir -p "$runtime_dir"
stamp="$runtime_dir/template.stamp"
desired_stamp="${template_hash}:${slice}${extra_stamp}"
current_stamp=""
if [ -f "$stamp" ]; then
	current_stamp=$(cat "$stamp")
fi

if [ "$current_stamp" != "$desired_stamp" ] ||
	[ ! -s "$runtime_dir/libgodot.a" ] ||
	[ ! -s "$runtime_dir/libMoltenVK.a" ]; then
	if [ "${PLATFORM_NAME:-iphonesimulator}" = "iphonesimulator" ]; then
		unzip -p "$template_zip" "libgodot.ios.release.xcframework/${slice}/libgodot.a" > "$runtime_dir/libgodot.x86_64.a"
		lipo -create "$runtime_dir/libgodot.x86_64.a" "$simulator_arm64_library" -output "$runtime_dir/libgodot.a"
		rm "$runtime_dir/libgodot.x86_64.a"
	else
		unzip -p "$template_zip" "libgodot.ios.release.xcframework/${slice}/libgodot.a" > "$runtime_dir/libgodot.a"
	fi
	unzip -p "$template_zip" "MoltenVK.xcframework/${slice}/libMoltenVK.a" > "$runtime_dir/libMoltenVK.a"
	printf '%s' "$desired_stamp" > "$stamp"
fi

source_pack="${repo_root}/android/app/src/main/assets/godot/la-ciudad-paciente.pck"
expected_pack_hash="ec581be95ef64baa22e6670c9a7300c55cdd86e905c87a2ede684dc1639d5a92"
actual_pack_hash=$(shasum -a 256 "$source_pack" | awk '{print $1}')
if [ "$actual_pack_hash" != "$expected_pack_hash" ]; then
	printf '%s\n' "The Android Godot pack changed; review and update the iOS pack bridge before building." >&2
	exit 1
fi

godot_editor="${GODOT_EDITOR:-}"
if [ -z "$godot_editor" ]; then
	if command -v godot >/dev/null 2>&1; then
		godot_editor=$(command -v godot)
	elif [ -x "/Applications/Godot.app/Contents/MacOS/Godot" ]; then
		godot_editor="/Applications/Godot.app/Contents/MacOS/Godot"
	fi
fi
if [ -z "$godot_editor" ] || [ ! -x "$godot_editor" ]; then
	cat >&2 <<'EOF'
The Godot 4.7.2 editor is required to compile the iOS protocol bridge.
Install the official editor or set GODOT_EDITOR to its executable path.
EOF
	exit 1
fi

godot_version=$("$godot_editor" --version)
case "$godot_version" in
	4.7.2.stable.*) ;;
	*)
		printf '%s\n' "Unexpected Godot editor version: ${godot_version}" >&2
		printf '%s\n' "The Android PCK bridge must be compiled with Godot 4.7.2.stable." >&2
		exit 1
		;;
esac

bridge_dir=$(mktemp -d "${runtime_dir}/protocol-bridge.XXXXXX")
trap 'rm -rf "$bridge_dir"' EXIT HUP INT TERM
mkdir -p \
	"$bridge_dir/scripts" \
	"$bridge_dir/scenes" \
	"$bridge_dir/minigames/puntos-calma/scripts"
cat > "$bridge_dir/project.godot" <<'EOF'
config_version=5

[application]
config/name="La Ciudad Paciente"
run/main_scene="res://scenes/Main.tscn"

[autoload]
AprendizajeVialProtocol="*res://scripts/ios_protocol.gd"

[rendering]
renderer/rendering_method="gl_compatibility"
EOF
cat > "$bridge_dir/scenes/Main.tscn" <<'EOF'
[gd_scene format=3]

[node name="Main" type="Node2D"]
EOF
cat > "$bridge_dir/export_presets.cfg" <<'EOF'
[preset.0]
name="Web"
platform="Web"
runnable=true
advanced_options=false
dedicated_server=false
custom_features=""
export_filter="all_resources"
include_filter=""
exclude_filter=""
export_path=""
encryption_include_filters=""
encryption_exclude_filters=""
encrypt_pck=false
encrypt_directory=false
script_export_mode=2

[preset.0.options]
custom_template/debug=""
custom_template/release=""
variant/extensions_support=false
variant/thread_support=false
vram_texture_compression/for_desktop=true
vram_texture_compression/for_mobile=true
html/export_icon=true
html/custom_html_shell=""
html/head_include=""
html/canvas_resize_policy=2
html/focus_canvas_on_start=true
html/experimental_virtual_keyboard=true
progressive_web_app/enabled=false
progressive_web_app/ensure_cross_origin_isolation_headers=false
progressive_web_app/offline_page=""
progressive_web_app/display=0
progressive_web_app/orientation=1
progressive_web_app/icon_144x144=""
progressive_web_app/icon_180x180=""
progressive_web_app/icon_512x512=""
progressive_web_app/background_color=Color(0, 0, 0, 1)
EOF
cp "${repo_root}/ios/Aprendizaje Vial/Aprendizaje Vial/GodotProtocolBridge.gd" \
	"$bridge_dir/scripts/ios_protocol.gd"
cp "${repo_root}/ios/tools/ios_pack_overrides/minigames/puntos-calma/scripts/distraction.gd" \
	"$bridge_dir/minigames/puntos-calma/scripts/distraction.gd"
cp "${repo_root}/ios/tools/ios_pack_overrides/minigames/puntos-calma/scripts/distraction.gd.uid" \
	"$bridge_dir/minigames/puntos-calma/scripts/distraction.gd.uid"
"$godot_editor" --headless --editor --path "$bridge_dir" --import
protocol_pack="$bridge_dir/protocol_bridge.pck"
"$godot_editor" --headless --path "$bridge_dir" --export-pack Web "$protocol_pack"
ios_override_pack="$protocol_pack"

python3 "${repo_root}/ios/tools/patch_godot_ios_pack.py" \
	"$source_pack" \
	"$protocol_pack" \
	"$ios_override_pack" \
	"$runtime_dir/data.pck"

if [ "${PLATFORM_NAME:-iphonesimulator}" = "iphonesimulator" ]; then
	if ! lipo "$runtime_dir/libgodot.a" -verify_arch arm64 >/dev/null 2>&1 ||
		! lipo "$runtime_dir/libgodot.a" -verify_arch x86_64 >/dev/null 2>&1; then
		printf '%s\n' "The combined Godot simulator library must contain arm64 and x86_64." >&2
		exit 1
	fi
else
	if ! lipo "$runtime_dir/libgodot.a" -verify_arch arm64 >/dev/null 2>&1; then
		printf '%s\n' "The Godot iOS device library does not contain the required arm64 slice." >&2
		exit 1
	fi
fi
