extends Control
class_name ActivityStatusHud

const RoundResourcesType = preload("res://addons/vial_minigame_framework/core/runtime/round_resources.gd")
const LIFE_ICON = preload("res://addons/vial_minigame_framework/ui/assets/status_life.svg")
const TIMER_ICON = preload("res://addons/vial_minigame_framework/ui/assets/status_timer.svg")

var _resources: RoundResourcesType
var _lives_value: Label
var _timer_value: Label
var _separator: ColorRect
var _panel: PanelContainer
var _component_visibility_requested := true

func _ready() -> void:
	mouse_filter = Control.MOUSE_FILTER_IGNORE
	focus_mode = Control.FOCUS_NONE
	_build_ui()
	visible = false

func bind_to_resources(resources: RoundResourcesType) -> void:
	if _resources != null:
		if _resources.lives_changed.is_connected(_on_lives_changed):
			_resources.lives_changed.disconnect(_on_lives_changed)
		if _resources.timer_changed.is_connected(_on_timer_changed):
			_resources.timer_changed.disconnect(_on_timer_changed)
	_resources = resources
	if _resources == null:
		visible = false
		return
	if not _resources.lives_changed.is_connected(_on_lives_changed):
		_resources.lives_changed.connect(_on_lives_changed)
	if not _resources.timer_changed.is_connected(_on_timer_changed):
		_resources.timer_changed.connect(_on_timer_changed)
	_update_content()

func get_preferred_width() -> float:
	if _resources == null:
		return 0.0
	if _resources.has_lives() and _resources.has_timer():
		return 160.0
	return 104.0

func get_hud_height() -> float:
	return 44.0

## Lets the shell preserve the configured hide transition across resource updates.
func set_component_visibility_requested(requested: bool) -> void:
	_component_visibility_requested = requested
	if requested:
		_update_content()

func _build_ui() -> void:
	_panel = PanelContainer.new()
	_panel.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	_panel.mouse_filter = Control.MOUSE_FILTER_IGNORE
	var style := StyleBoxFlat.new()
	style.bg_color = Color("#291531")
	style.border_color = Color("#7A3F80")
	style.set_border_width_all(1)
	style.set_corner_radius_all(14)
	style.shadow_color = Color(0.08, 0.035, 0.11, 0.45)
	style.shadow_size = 4
	style.shadow_offset = Vector2(0.0, 2.0)
	style.content_margin_left = 9.0
	style.content_margin_right = 9.0
	style.content_margin_top = 4.0
	style.content_margin_bottom = 4.0
	_panel.add_theme_stylebox_override("panel", style)
	add_child(_panel)

	var row := HBoxContainer.new()
	row.alignment = BoxContainer.ALIGNMENT_CENTER
	row.add_theme_constant_override("separation", 8)
	row.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_panel.add_child(row)

	var lives_item := _make_status_item(LIFE_ICON, "VIDAS", "3")
	_lives_value = lives_item.get_node("Labels/Value") as Label
	lives_item.name = "LivesStatus"
	row.add_child(lives_item)

	_separator = ColorRect.new()
	_separator.custom_minimum_size = Vector2(1.0, 22.0)
	_separator.color = Color("#7A3F80")
	_separator.mouse_filter = Control.MOUSE_FILTER_IGNORE
	row.add_child(_separator)

	var timer_item := _make_status_item(TIMER_ICON, "TIEMPO", "00:00")
	_timer_value = timer_item.get_node("Labels/Value") as Label
	timer_item.name = "TimerStatus"
	row.add_child(timer_item)

func _make_status_item(icon_texture: Texture2D, caption: String, initial_value: String) -> Control:
	var item := HBoxContainer.new()
	item.add_theme_constant_override("separation", 5)
	item.mouse_filter = Control.MOUSE_FILTER_IGNORE
	var icon := TextureRect.new()
	icon.texture = icon_texture
	icon.custom_minimum_size = Vector2(18.0, 18.0)
	icon.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	icon.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_CENTERED
	icon.mouse_filter = Control.MOUSE_FILTER_IGNORE
	item.add_child(icon)
	var labels := VBoxContainer.new()
	labels.name = "Labels"
	labels.alignment = BoxContainer.ALIGNMENT_CENTER
	labels.add_theme_constant_override("separation", 0)
	labels.mouse_filter = Control.MOUSE_FILTER_IGNORE
	item.add_child(labels)
	var caption_label := Label.new()
	caption_label.text = caption
	caption_label.add_theme_font_size_override("font_size", 8)
	caption_label.add_theme_color_override("font_color", Color("#D9B8E0"))
	caption_label.add_theme_constant_override("line_spacing", 0)
	caption_label.mouse_filter = Control.MOUSE_FILTER_IGNORE
	labels.add_child(caption_label)
	var value_label := Label.new()
	value_label.name = "Value"
	value_label.text = initial_value
	value_label.add_theme_font_size_override("font_size", 15)
	value_label.add_theme_color_override("font_color", Color("#FFFBFC"))
	value_label.add_theme_color_override("font_shadow_color", Color(0.0, 0.0, 0.0, 0.24))
	value_label.add_theme_constant_override("shadow_offset_x", 0)
	value_label.add_theme_constant_override("shadow_offset_y", 1)
	value_label.add_theme_constant_override("shadow_outline_size", 1)
	value_label.mouse_filter = Control.MOUSE_FILTER_IGNORE
	labels.add_child(value_label)
	return item

func _update_content() -> void:
	if _resources == null or _lives_value == null:
		return
	var show_lives := _resources.has_lives()
	var show_timer := _resources.has_timer()
	_lives_value.get_parent().get_parent().visible = show_lives
	_timer_value.get_parent().get_parent().visible = show_timer
	_separator.visible = show_lives and show_timer
	if show_lives:
		_lives_value.text = str(_resources.lives_remaining)
	if show_timer:
		_set_timer_text(_resources.timer_remaining_seconds)
	if not show_lives and not show_timer:
		visible = false
	elif _component_visibility_requested:
		visible = true
	var width := get_preferred_width()
	size = Vector2(width, get_hud_height())
	custom_minimum_size = size

func _set_timer_text(remaining_seconds: float) -> void:
	if _timer_value == null:
		return
	var seconds := maxi(ceili(remaining_seconds), 0)
	var minutes := floori(float(seconds) / 60.0)
	_timer_value.text = "%02d:%02d" % [minutes, seconds % 60]
	_timer_value.add_theme_color_override(
		"font_color",
		Color("#F05254") if seconds <= 10 else Color("#FFFBFC")
	)

func _on_lives_changed(remaining: int, _maximum: int) -> void:
	if _lives_value != null:
		_lives_value.text = str(remaining)

func _on_timer_changed(remaining_seconds: float, _duration_seconds: float) -> void:
	_set_timer_text(remaining_seconds)
