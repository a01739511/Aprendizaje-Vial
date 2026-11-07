extends RefCounted
class_name VialIconShadow

const OUTLINE_OFFSETS := [
	Vector2(-1.25, -1.25),
	Vector2(0.0, -1.5),
	Vector2(1.25, -1.25),
	Vector2(-1.5, 0.0),
	Vector2(1.5, 0.0),
	Vector2(-1.25, 1.25),
	Vector2(0.0, 1.5),
	Vector2(1.25, 1.25),
]
const SHADOW_OFFSETS := [Vector2(-2.0, 2.0), Vector2(0.0, 2.2), Vector2(2.0, 2.0)]
const OUTLINE_COLOR := Color(0.025, 0.018, 0.035, 0.82)
const SHADOW_COLOR := Color(0.01, 0.008, 0.018, 0.32)

## Draws a dark silhouette behind a foreground glyph without changing its size or tint.
static func draw_behind(canvas_item: CanvasItem, texture: Texture2D, icon_rect: Rect2) -> void:
	if texture == null:
		return
	for offset: Vector2 in SHADOW_OFFSETS:
		canvas_item.draw_texture_rect(
			texture,
			Rect2(icon_rect.position + offset, icon_rect.size),
			false,
			SHADOW_COLOR
		)
	for offset: Vector2 in OUTLINE_OFFSETS:
		canvas_item.draw_texture_rect(
			texture,
			Rect2(icon_rect.position + offset, icon_rect.size),
			false,
			OUTLINE_COLOR
		)
