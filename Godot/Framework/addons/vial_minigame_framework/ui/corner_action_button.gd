extends TextureButton
class_name CornerActionButton

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")

static var _masked_texture_cache: Dictionary = {}

## Click rate is limited independently for each corner (maximum 7.5 clicks/second).
@export_range(133.333, 2000.0, 1.0) var click_interval_msec: float = 1000.0 / 7.5
@export var feedback_tint := Color(0.82, 0.76, 1.0, 1.0)

signal corner_pressed(seat: int)

var seat := -1
var _last_accepted_click_usec := -1
var _press_accepted := false
var _shadow_layers: Array[TextureRect] = []
var _pressed_overlay: TextureRect
var _center_icon: TextureRect

const SHADOW_LAYERS := [
	{"spread": 9.0, "offset": Vector2(0.0, 5.0), "color": Color(0.055, 0.025, 0.11, 0.14)},
	{"spread": 4.0, "offset": Vector2(0.0, 3.0), "color": Color(0.055, 0.025, 0.11, 0.16)},
]
const PRESSED_OVERLAY_COLOR := Color(0.16, 0.08, 0.25, 0.12)
const CENTER_ICON_SIZE_RATIO := 0.34
const CENTER_ICON_OFFSET_RATIO := 0.28
const CENTER_ICON_MIN_SIZE := 30.0
const CENTER_ICON_MAX_SIZE := 72.0

func _ready() -> void:
	ignore_texture_size = true
	stretch_mode = TextureButton.STRETCH_SCALE
	focus_mode = Control.FOCUS_NONE
	mouse_filter = Control.MOUSE_FILTER_STOP
	modulate = Color.WHITE
	_create_external_shadow()
	resized.connect(_update_external_shadow)
	button_down.connect(_on_button_down)
	button_up.connect(_on_button_up)
	pressed.connect(_on_pressed)
	_update_external_shadow()

func _create_external_shadow() -> void:
	if texture_normal == null:
		return
	for layer_style in SHADOW_LAYERS:
		var shadow := TextureRect.new()
		shadow.texture = texture_normal
		shadow.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
		shadow.stretch_mode = TextureRect.STRETCH_SCALE
		shadow.mouse_filter = Control.MOUSE_FILTER_IGNORE
		shadow.focus_mode = Control.FOCUS_NONE
		shadow.show_behind_parent = true
		shadow.modulate = layer_style["color"]
		add_child(shadow)
		_shadow_layers.append(shadow)
	_pressed_overlay = TextureRect.new()
	_pressed_overlay.texture = texture_normal
	_pressed_overlay.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	_pressed_overlay.stretch_mode = TextureRect.STRETCH_SCALE
	_pressed_overlay.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_pressed_overlay.focus_mode = Control.FOCUS_NONE
	_pressed_overlay.modulate = PRESSED_OVERLAY_COLOR
	_pressed_overlay.visible = false
	_pressed_overlay.z_index = 1
	add_child(_pressed_overlay)

static func create_corner_texture(source_texture: Texture2D, target_seat: int) -> Texture2D:
	if source_texture == null:
		return null
	var cache_key := "%d:%d" % [source_texture.get_instance_id(), target_seat]
	if _masked_texture_cache.has(cache_key):
		return _masked_texture_cache[cache_key] as Texture2D
	var source_image := source_texture.get_image()
	if source_image == null or source_image.is_empty():
		return source_texture
	var image := source_image.duplicate()
	image.resize(256, 256, Image.INTERPOLATE_LANCZOS)
	image.convert(Image.FORMAT_RGBA8)
	var corner_origin := Vector2.ZERO
	match target_seat:
		ActivityConfigType.Seat.TOP_RIGHT:
			corner_origin = Vector2(1.0, 0.0)
		ActivityConfigType.Seat.BOTTOM_LEFT:
			corner_origin = Vector2(0.0, 1.0)
		ActivityConfigType.Seat.BOTTOM_RIGHT:
			corner_origin = Vector2.ONE
	var antialias_width := 2.0 / 256.0
	var inner_radius_squared := (1.0 - antialias_width) * (1.0 - antialias_width)
	var outer_radius_squared := (1.0 + antialias_width) * (1.0 + antialias_width)
	for y in 256:
		var uv_y := (float(y) + 0.5) / 256.0
		for x in 256:
			var uv_x := (float(x) + 0.5) / 256.0
			var distance_squared := Vector2(uv_x, uv_y).distance_squared_to(corner_origin)
			var color: Color = image.get_pixel(x, y)
			if distance_squared >= outer_radius_squared:
				color.a = 0.0
			elif distance_squared > inner_radius_squared:
				color.a *= (outer_radius_squared - distance_squared) / (outer_radius_squared - inner_radius_squared)
			image.set_pixel(x, y, color)
	var masked_texture := ImageTexture.create_from_image(image)
	if _masked_texture_cache.size() >= 16:
		_masked_texture_cache.clear()
	_masked_texture_cache[cache_key] = masked_texture
	return masked_texture

func _update_external_shadow() -> void:
	for index in _shadow_layers.size():
		var layer_style: Dictionary = SHADOW_LAYERS[index]
		var shadow := _shadow_layers[index]
		var spread: float = layer_style["spread"]
		shadow.position = Vector2(-spread, -spread) + layer_style["offset"]
		shadow.size = size + Vector2.ONE * spread * 2.0
	if is_instance_valid(_pressed_overlay):
		_pressed_overlay.position = Vector2.ZERO
		_pressed_overlay.size = size
	_update_center_icon_layout()

## Sets the optional player/action symbol shown over the corner button.
func set_center_icon(icon_texture: Texture2D) -> void:
	if not is_instance_valid(_center_icon):
		_center_icon = TextureRect.new()
		_center_icon.name = "CenterIcon"
		_center_icon.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
		_center_icon.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_CENTERED
		_center_icon.mouse_filter = Control.MOUSE_FILTER_IGNORE
		_center_icon.focus_mode = Control.FOCUS_NONE
		_center_icon.z_index = 2
		add_child(_center_icon)
	_center_icon.texture = icon_texture
	_center_icon.visible = icon_texture != null
	_update_center_icon_layout()

## Rotates the symbol to match the player profile assigned to this corner.
func set_center_icon_rotation(rotation_radians: float) -> void:
	if not is_instance_valid(_center_icon):
		return
	_center_icon.pivot_offset = _center_icon.size * 0.5
	_center_icon.rotation = rotation_radians

func _update_center_icon_layout() -> void:
	if not is_instance_valid(_center_icon) or _center_icon.texture == null:
		return
	var radius := minf(size.x, size.y)
	var icon_extent := clampf(radius * CENTER_ICON_SIZE_RATIO, CENTER_ICON_MIN_SIZE, CENTER_ICON_MAX_SIZE)
	# Keep the icon on a 45-degree diagonal toward the screen-corner center without crowding the vertex.
	var center_offset := radius * CENTER_ICON_OFFSET_RATIO
	var icon_center := Vector2(center_offset, center_offset)
	match seat:
		ActivityConfigType.Seat.TOP_RIGHT:
			icon_center.x = size.x - center_offset
		ActivityConfigType.Seat.BOTTOM_LEFT:
			icon_center.y = size.y - center_offset
		ActivityConfigType.Seat.BOTTOM_RIGHT:
			icon_center = Vector2(size.x - center_offset, size.y - center_offset)
	_center_icon.size = Vector2.ONE * icon_extent
	_center_icon.position = icon_center - _center_icon.size * 0.5
	_center_icon.pivot_offset = _center_icon.size * 0.5

## The hit area follows the visible quarter-circle, not its transparent square.
func _has_point(point: Vector2) -> bool:
	if not Rect2(Vector2.ZERO, size).has_point(point):
		return false
	var corner_origin := Vector2.ZERO
	match seat:
		ActivityConfigType.Seat.TOP_RIGHT:
			corner_origin = Vector2(size.x, 0.0)
		ActivityConfigType.Seat.BOTTOM_LEFT:
			corner_origin = Vector2(0.0, size.y)
		ActivityConfigType.Seat.BOTTOM_RIGHT:
			corner_origin = size
		ActivityConfigType.Seat.TOP_LEFT:
			corner_origin = Vector2.ZERO
		_:
			return false
	var radius := minf(size.x, size.y)
	return point.distance_squared_to(corner_origin) <= radius * radius

func _on_pressed() -> void:
	if not _press_accepted:
		return
	_press_accepted = false
	corner_pressed.emit(seat)

func _on_button_down() -> void:
	var now_usec := Time.get_ticks_usec()
	var minimum_interval_usec := maxf(1000.0 / 7.5, click_interval_msec) * 1000.0
	if _last_accepted_click_usec >= 0 and now_usec - _last_accepted_click_usec < minimum_interval_usec:
		_press_accepted = false
		return
	_last_accepted_click_usec = now_usec
	_press_accepted = true
	modulate = feedback_tint
	_set_press_contact_feedback(true)

func _on_button_up() -> void:
	modulate = Color.WHITE
	_set_press_contact_feedback(false)

func _set_press_contact_feedback(pressed: bool) -> void:
	for shadow in _shadow_layers:
		if is_instance_valid(shadow):
			shadow.visible = not pressed
	if is_instance_valid(_pressed_overlay):
		_pressed_overlay.visible = pressed

func _notification(what: int) -> void:
	if what == NOTIFICATION_WM_WINDOW_FOCUS_OUT:
		_press_accepted = false
		modulate = Color.WHITE
		_set_press_contact_feedback(false)
