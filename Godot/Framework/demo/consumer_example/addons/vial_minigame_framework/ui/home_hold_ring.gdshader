shader_type canvas_item;

const float FULL_TURN = 6.28318530718;

uniform vec2 control_size = vec2(144.0, 144.0);
uniform float progress : hint_range(0.0, 1.0) = 0.0;
uniform float ring_width = 10.0;
uniform vec4 background_color : source_color = vec4(1.0, 1.0, 1.0, 0.24);
uniform vec4 progress_color : source_color = vec4(0.96, 0.79, 0.33, 1.0);

void fragment() {
	vec2 point = (UV - vec2(0.5)) * control_size;
	float min_dimension = min(control_size.x, control_size.y);
	float radius = max(min_dimension * 0.5 - ring_width, 1.0);
	float distance_from_stroke = abs(length(point) - radius);
	float antialias_width = max(fwidth(distance_from_stroke), 0.75);
	float ring_alpha = 1.0 - smoothstep(
		ring_width * 0.5 - antialias_width,
		ring_width * 0.5 + antialias_width,
		distance_from_stroke
	);

	float angle = atan(point.x, -point.y);
	if (angle < 0.0) {
		angle += FULL_TURN;
	}
	float progress_angle = clamp(progress, 0.0, 1.0) * FULL_TURN;
	float angular_antialias = max(fwidth(angle), 0.001);
	float fill_alpha = 0.0;
	if (progress >= 1.0) {
		fill_alpha = 1.0;
	} else if (progress > 0.0) {
		fill_alpha = 1.0 - smoothstep(
			progress_angle - angular_antialias,
			progress_angle + angular_antialias,
			angle
		);
	}

	vec4 ring_color = mix(background_color, progress_color, fill_alpha);
	ring_color.a *= ring_alpha;
	COLOR = ring_color * COLOR;
}
