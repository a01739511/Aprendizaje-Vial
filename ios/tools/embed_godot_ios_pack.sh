#!/bin/sh
set -eu

source_pack="${DERIVED_FILE_DIR}/GodotRuntime/data.pck"
destination="${TARGET_BUILD_DIR}/${UNLOCALIZED_RESOURCES_FOLDER_PATH}/${PRODUCT_NAME}.pck"
if [ ! -s "$source_pack" ]; then
	printf '%s\n' "Prepared Godot iOS data.pck was not found." >&2
	exit 1
fi
mkdir -p "$(dirname "$destination")"
cp "$source_pack" "$destination"
