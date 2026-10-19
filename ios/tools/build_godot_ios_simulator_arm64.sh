#!/bin/sh
set -eu

repo_root=$(cd "$(dirname "$0")/../.." && pwd)
godot_cache="${repo_root}/ios/.build/Godot"
source_archive="${godot_cache}/godot-4.7.2-stable.tar.xz"
source_dir="${GODOT_SOURCE_DIR:-${godot_cache}/godot-4.7.2-stable}"
arm64_simulator_library="${godot_cache}/libgodot.ios.template_release.arm64.simulator.a"
expected_source_hash="a18ce0ccec3ecc40b0dd6c4f5132ca934e9fb7c2979717940ff32aee1eb35481"

mkdir -p "$godot_cache"
if [ ! -f "${source_dir}/SConstruct" ]; then
	if [ ! -f "$source_archive" ]; then
		if command -v gh >/dev/null 2>&1; then
			gh release download 4.7.2-stable -R godotengine/godot \
				-p godot-4.7.2-stable.tar.xz -D "$godot_cache"
		else
			curl --fail --location --retry 3 \
				"https://github.com/godotengine/godot/releases/download/4.7.2-stable/godot-4.7.2-stable.tar.xz" \
				-o "$source_archive"
		fi
	fi
	actual_source_hash=$(shasum -a 256 "$source_archive" | awk '{print $1}')
	if [ "$actual_source_hash" != "$expected_source_hash" ]; then
		printf '%s\n' "Unexpected Godot source archive hash: ${actual_source_hash}" >&2
		exit 1
	fi
	mkdir -p "$source_dir"
	tar -xJf "$source_archive" -C "$source_dir" --strip-components=1
fi

if ! grep -Eq '^major = 4$' "${source_dir}/version.py" ||
	! grep -Eq '^minor = 7$' "${source_dir}/version.py" ||
	! grep -Eq '^patch = 2$' "${source_dir}/version.py" ||
	! grep -Eq '^status = "stable"$' "${source_dir}/version.py"; then
	printf '%s\n' "GODOT_SOURCE_DIR must contain Godot 4.7.2 stable source." >&2
	exit 1
fi

scons_bin="${GODOT_SCONS_BIN:-}"
if [ -z "$scons_bin" ]; then
	scons_bin=$(command -v scons || true)
fi
if [ -z "$scons_bin" ] || [ ! -x "$scons_bin" ]; then
	cat >&2 <<'EOF'
SCons 4.4 or newer is required to compile the arm64 simulator slice.
Install it with `python3 -m pip install scons` or set GODOT_SCONS_BIN to its executable.
EOF
	exit 1
fi

jobs="${GODOT_BUILD_JOBS:-4}"
(
	cd "$source_dir"
	"$scons_bin" platform=ios target=template_release arch=arm64 ios_simulator=yes -j "$jobs"
)

built_library="${source_dir}/bin/libgodot.ios.template_release.arm64.simulator.a"
if [ ! -s "$built_library" ] || ! lipo -verify_arch arm64 "$built_library" >/dev/null 2>&1; then
	printf '%s\n' "Godot SCons did not produce an arm64 iOS Simulator library at ${built_library}." >&2
	exit 1
fi

cp "$built_library" "$arm64_simulator_library"
printf '%s\n' "Prepared Godot 4.7.2 arm64 simulator library: ${arm64_simulator_library}"
