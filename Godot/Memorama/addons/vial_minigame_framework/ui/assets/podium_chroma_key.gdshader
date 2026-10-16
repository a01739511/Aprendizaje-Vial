shader_type canvas_item;

uniform vec3 key_color : source_color = vec3(1.0, 0.0, 1.0);
uniform float key_start = 0.08;
uniform float key_end = 0.84;
uniform float spill_removal = 0.78;
uniform bool chroma_key_enabled = true;
uniform float saturation = 1.0;
uniform bool clip_bottom_corners = false;
uniform vec2 bottom_corner_radii = vec2(0.11, 0.11);

// In fragment(), Godot's COLOR already contains TEXTURE. Keep the node tint
// separately so saturation correction does not reintroduce source color.
varying vec4 canvas_tint;

void vertex() {
	canvas_tint = COLOR;
}

void fragment() {
	vec4 source = texture(TEXTURE, UV);
	float key_distance = distance(source.rgb, key_color);
	float opacity = 1.0;
	if (chroma_key_enabled) {
		opacity = smoothstep(key_start, key_end, key_distance);
	}
	if (clip_bottom_corners) {
		vec2 radii = max(bottom_corner_radii, vec2(0.001));
		if (UV.x < radii.x && UV.y > 1.0 - radii.y) {
			vec2 corner = vec2((radii.x - UV.x) / radii.x, (UV.y - (1.0 - radii.y)) / radii.y);
			opacity *= 1.0 - smoothstep(0.97, 1.03, length(corner));
		} else if (UV.x > 1.0 - radii.x && UV.y > 1.0 - radii.y) {
			vec2 corner = vec2((UV.x - (1.0 - radii.x)) / radii.x, (UV.y - (1.0 - radii.y)) / radii.y);
			opacity *= 1.0 - smoothstep(0.97, 1.03, length(corner));
		}
	}
	float spill = (1.0 - opacity) * spill_removal;
	vec3 corrected_rgb = mix(source.rgb, vec3(source.g), spill);
	float luminance = dot(corrected_rgb, vec3(0.2126, 0.7152, 0.0722));
	corrected_rgb = mix(vec3(luminance), corrected_rgb, clamp(saturation, 0.0, 1.0));
	COLOR = vec4(corrected_rgb * canvas_tint.rgb, source.a * opacity * canvas_tint.a);
}
