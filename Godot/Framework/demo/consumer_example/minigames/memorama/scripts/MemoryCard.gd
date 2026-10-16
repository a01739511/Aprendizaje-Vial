extends Button
class_name MemoryCard

const CARD_BACK_TEXTURE = preload("res://minigames/memorama/assets/art/card_back.png")
const DEFINITION_FACE_EXPANSION_RATIO := 0.024

signal card_selected(card_index: int)

var _card_index := -1
var _definition: Dictionary = {}
var _kind := "definition"
var _revealed := false
var _matched := false
var _wrong := false
var _selected := false
var _flip_animating := false
var _card_size := Vector2(240.0, 240.0)
var _back_texture: TextureRect
var _front_face: TextureRect
var _flip_tween: Tween


func _ready() -> void:
	text = ""
	focus_mode = Control.FOCUS_NONE
	mouse_default_cursor_shape = Control.CURSOR_POINTING_HAND
	add_theme_color_override("font_color", Color.TRANSPARENT)
	add_theme_color_override("font_hover_color", Color.TRANSPARENT)
	add_theme_color_override("font_pressed_color", Color.TRANSPARENT)
	add_theme_stylebox_override("normal", StyleBoxEmpty.new())
	add_theme_stylebox_override("hover", StyleBoxEmpty.new())
	add_theme_stylebox_override("pressed", StyleBoxEmpty.new())
	add_theme_stylebox_override("disabled", StyleBoxEmpty.new())
	add_theme_stylebox_override("focus", StyleBoxEmpty.new())

	_back_texture = _create_texture_rect("CardBackTexture", CARD_BACK_TEXTURE)
	add_child(_back_texture)
	_front_face = _create_texture_rect("FrontFace", null)
	add_child(_front_face)

	pressed.connect(_on_pressed)
	_refresh_view()


func _create_texture_rect(node_name: String, texture: Texture2D) -> TextureRect:
	var texture_rect := TextureRect.new()
	texture_rect.name = node_name
	texture_rect.texture = texture
	texture_rect.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	texture_rect.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	texture_rect.stretch_mode = TextureRect.STRETCH_SCALE
	texture_rect.texture_filter = CanvasItem.TEXTURE_FILTER_LINEAR
	texture_rect.mouse_filter = Control.MOUSE_FILTER_IGNORE
	return texture_rect


func configure(card_index: int, definition: Dictionary, kind: String) -> void:
	_card_index = card_index
	_definition = definition.duplicate(true)
	_kind = kind
	if is_node_ready():
		_refresh_view()


func set_card_size(value: Vector2) -> void:
	_card_size = value
	custom_minimum_size = value
	size = value
	_place_content()


func reveal() -> void:
	if _revealed or _matched:
		return
	_revealed = true
	_wrong = false
	_selected = true
	_animate_flip()


func conceal() -> void:
	if _matched or not _revealed:
		return
	_revealed = false
	_selected = false
	_animate_flip()


func mark_matched() -> void:
	if _flip_tween != null and _flip_tween.is_running():
		_flip_tween.kill()
	_flip_tween = null
	_flip_animating = false
	scale = Vector2.ONE
	_matched = true
	_revealed = true
	_wrong = false
	_selected = false
	_refresh_view()


func mark_wrong() -> void:
	if not _revealed or _matched:
		return
	_wrong = true
	_selected = false
	_refresh_view()


func is_revealed() -> bool:
	return _revealed


func is_matched() -> bool:
	return _matched


func definition_id() -> String:
	return str(_definition.get("definition_id", ""))


func card_kind() -> String:
	return _kind


func _on_pressed() -> void:
	if not _revealed and not _matched and not _flip_animating:
		card_selected.emit(_card_index)


func _animate_flip() -> void:
	if _flip_tween != null and _flip_tween.is_running():
		_flip_tween.kill()
		scale = Vector2.ONE
	pivot_offset = size * 0.5
	_flip_animating = true
	_flip_tween = create_tween()
	_flip_tween.tween_property(self, "scale:x", 0.04, 0.12).set_trans(Tween.TRANS_CUBIC).set_ease(Tween.EASE_IN)
	_flip_tween.tween_callback(_refresh_view)
	_flip_tween.tween_property(self, "scale:x", 1.0, 0.14).set_trans(Tween.TRANS_CUBIC).set_ease(Tween.EASE_OUT)
	_flip_tween.tween_callback(_finish_flip)


func _finish_flip() -> void:
	scale = Vector2.ONE
	_flip_animating = false
	_flip_tween = null


func _refresh_view() -> void:
	if _back_texture == null or _front_face == null:
		return
	if not _revealed:
		_wrong = false
	_back_texture.visible = not _revealed
	var front_texture := _definition.get("definition_texture") as Texture2D
	if _kind == "icon":
		front_texture = _definition.get("icon_texture") as Texture2D
	_front_face.texture = front_texture
	_front_face.visible = _revealed and front_texture != null
	_apply_front_tint()
	_place_content()


func _apply_front_tint() -> void:
	var tint := Color.WHITE
	if _wrong:
		tint = Color("#f39a9e")
	elif _matched:
		tint = Color("#9ce6a5")
	elif _selected:
		tint = Color("#fff9e6")
	_front_face.modulate = tint


func _place_content() -> void:
	if _back_texture == null or _front_face == null:
		return
	_back_texture.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	_front_face.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	var shortest_side := minf(size.x if size.x > 0.0 else _card_size.x, size.y if size.y > 0.0 else _card_size.y)
	var expansion := shortest_side * DEFINITION_FACE_EXPANSION_RATIO * 0.5
	_front_face.offset_left = -expansion
	_front_face.offset_top = -expansion
	_front_face.offset_right = expansion
	_front_face.offset_bottom = expansion


func _notification(what: int) -> void:
	if what == NOTIFICATION_RESIZED:
		pivot_offset = size * 0.5
		_place_content()
