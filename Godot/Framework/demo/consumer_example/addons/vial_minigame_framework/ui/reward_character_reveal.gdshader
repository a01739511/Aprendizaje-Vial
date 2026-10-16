shader_type canvas_item;

uniform vec2 reveal_origin_screen = vec2(0.0, 0.0);
uniform vec2 reveal_direction_screen = vec2(0.0, -1.0);

void fragment() {
	vec2 pixel_position = SCREEN_UV / SCREEN_PIXEL_SIZE;
	vec2 direction = normalize(reveal_direction_screen);
	if (dot(pixel_position - reveal_origin_screen, direction) < 0.0) {
		discard;
	}
	COLOR = texture(TEXTURE, UV) * COLOR;
}
