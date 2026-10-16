extends Control
class_name DevelopmentPrincipleNotification

const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const DEFAULT_DURATION_SECONDS := 2.25
const TRANSITION_SECONDS := 0.45
const NOTIFICATION_HEIGHT := 74.0
const INITIAL_CONTAINER_WIDTH := 48.0
const ACCENT_WIDTH := 16.0
const CONTAINER_CORNER_RADIUS := 8
const NOTIFICATION_PURPLE := Color("#622066")
const NOTIFICATION_RED := Color("#E02621")
const NOTIFICATION_WHITE := Color("#FFFFF1")
const VERTICAL_SAFE_MARGIN := 12.0
const VERTICAL_CENTER_INSET_RATIO := 0.18
const HOME_CLEARANCE_INSET := 88.0

var _background_panel: Panel
var _content_clip: Control
var _content_panel: PanelContainer
var _principle_label: Label
var _target_size := Vector2(360.0, NOTIFICATION_HEIGHT)
var _center_x := 0.0
var _target_y := 0.0
var _requested_width := 360.0
var _display_edge := MinigameDefinitionType.DevelopmentNotificationEdge.TOP
var _display_tween: Tween
var _reveal_progress := 0.0

func _ready() -> void:
	mouse_filter = Control.MOUSE_FILTER_IGNORE
	focus_mode = Control.FOCUS_NONE
	clip_contents = true
	z_index = 30
	_build_ui()
	var parent_control := get_parent() as Control
	if parent_control != null and not parent_control.resized.is_connected(_on_parent_resized):
		parent_control.resized.connect(_on_parent_resized)
	_update_layout()
	_set_reveal_progress(0.0)

## Shows a small, non-interactive notice. The duration includes both reveal
## transitions and the time the complete message remains visible.
func show_notification(
		principle: String,
		duration_seconds: float = DEFAULT_DURATION_SECONDS,
		max_width: float = 360.0,
		display_edge: int = MinigameDefinitionType.DevelopmentNotificationEdge.TOP
) -> void:
	if principle.strip_edges().is_empty():
		queue_free()
		return
	if _principle_label == null:
		_build_ui()
	if _display_tween != null and _display_tween.is_running():
		_display_tween.kill()
	_principle_label.text = principle.strip_edges()
	_requested_width = maxf(max_width, 180.0)
	_display_edge = display_edge
	_update_layout()
	_set_reveal_progress(0.0)

	var total_duration := maxf(duration_seconds, 0.1)
	var transition_duration := minf(TRANSITION_SECONDS, total_duration * 0.24)
	var visible_hold_duration := maxf(total_duration - transition_duration * 2.0, 0.0)
	_display_tween = create_tween()
	var opening := _display_tween.tween_method(_set_reveal_progress, 0.0, 1.0, transition_duration)
	opening.set_trans(Tween.TRANS_CUBIC)
	opening.set_ease(Tween.EASE_OUT)
	_display_tween.tween_interval(visible_hold_duration)
	var closing := _display_tween.tween_method(_set_reveal_progress, 1.0, 0.0, transition_duration)
	closing.set_trans(Tween.TRANS_CUBIC)
	closing.set_ease(Tween.EASE_IN)
	_display_tween.tween_callback(queue_free)

## Closes the notice immediately with its normal horizontal contraction.
func dismiss_for_screen_transition() -> float:
	if _display_tween != null and _display_tween.is_running():
		_display_tween.kill()
	if not is_inside_tree() or _reveal_progress <= 0.0:
		queue_free()
		return 0.0
	_display_tween = create_tween()
	_display_tween.set_trans(Tween.TRANS_CUBIC)
	_display_tween.set_ease(Tween.EASE_IN)
	_display_tween.tween_method(_set_reveal_progress, _reveal_progress, 0.0, TRANSITION_SECONDS)
	_display_tween.tween_callback(queue_free)
	return TRANSITION_SECONDS

func _build_ui() -> void:
	if _background_panel != null:
		return
	_background_panel = Panel.new()
	_background_panel.name = "StretchingRoundedContainer"
	_background_panel.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_background_panel.focus_mode = Control.FOCUS_NONE
	_background_panel.set_anchors_preset(Control.PRESET_TOP_LEFT)
	var background_style := StyleBoxFlat.new()
	background_style.bg_color = NOTIFICATION_PURPLE
	background_style.border_color = NOTIFICATION_PURPLE
	background_style.set_border_width_all(0)
	background_style.set_corner_radius_all(CONTAINER_CORNER_RADIUS)
	background_style.shadow_color = Color(0.08, 0.025, 0.09, 0.28)
	background_style.shadow_size = 5
	background_style.shadow_offset = Vector2(0.0, 2.0)
	_background_panel.add_theme_stylebox_override("panel", background_style)
	add_child(_background_panel)

	_content_clip = Control.new()
	_content_clip.name = "ClippedFixedSizeContent"
	_content_clip.clip_contents = true
	_content_clip.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_content_clip.focus_mode = Control.FOCUS_NONE
	_content_clip.set_anchors_preset(Control.PRESET_TOP_LEFT)
	add_child(_content_clip)

	_content_panel = PanelContainer.new()
	_content_panel.name = "FixedSizeContent"
	_content_panel.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_content_panel.focus_mode = Control.FOCUS_NONE
	_content_panel.set_anchors_preset(Control.PRESET_TOP_LEFT)
	var transparent_style := StyleBoxFlat.new()
	transparent_style.bg_color = Color(0.0, 0.0, 0.0, 0.0)
	transparent_style.border_color = Color(0.0, 0.0, 0.0, 0.0)
	transparent_style.set_border_width_all(0)
	transparent_style.set_corner_radius_all(0)
	transparent_style.shadow_size = 0
	transparent_style.content_margin_left = 0.0
	transparent_style.content_margin_right = 14.0
	transparent_style.content_margin_top = 0.0
	transparent_style.content_margin_bottom = 0.0
	_content_panel.add_theme_stylebox_override("panel", transparent_style)
	_content_clip.add_child(_content_panel)

	var row := HBoxContainer.new()
	row.add_theme_constant_override("separation", 0)
	row.mouse_filter = Control.MOUSE_FILTER_IGNORE
	row.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	row.size_flags_vertical = Control.SIZE_EXPAND_FILL
	_content_panel.add_child(row)
	var accent := Panel.new()
	accent.name = "FullHeightRedAccent"
	accent.custom_minimum_size = Vector2(ACCENT_WIDTH, 0.0)
	accent.size_flags_vertical = Control.SIZE_EXPAND_FILL
	accent.mouse_filter = Control.MOUSE_FILTER_IGNORE
	var accent_style := StyleBoxFlat.new()
	accent_style.bg_color = NOTIFICATION_RED
	accent_style.set_corner_radius_all(CONTAINER_CORNER_RADIUS)
	accent_style.corner_radius_top_right = 0
	accent_style.corner_radius_bottom_right = 0
	accent.add_theme_stylebox_override("panel", accent_style)
	row.add_child(accent)
	var column := VBoxContainer.new()
	column.add_theme_constant_override("separation", 2)
	column.mouse_filter = Control.MOUSE_FILTER_IGNORE
	column.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	column.size_flags_vertical = Control.SIZE_EXPAND_FILL
	row.add_child(column)
	var title := Label.new()
	title.text = "PRINCIPIO A DESARROLLAR"
	title.add_theme_font_size_override("font_size", 16)
	title.add_theme_color_override("font_color", NOTIFICATION_WHITE)
	title.mouse_filter = Control.MOUSE_FILTER_IGNORE
	column.add_child(title)
	var title_font := FontVariation.new()
	title_font.base_font = title.get_theme_font("font")
	title_font.variation_embolden = 0.8
	title.add_theme_font_override("font", title_font)
	_principle_label = Label.new()
	_principle_label.add_theme_font_size_override("font_size", 13)
	_principle_label.add_theme_color_override("font_color", NOTIFICATION_WHITE)
	_principle_label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	_principle_label.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_principle_label.mouse_filter = Control.MOUSE_FILTER_IGNORE
	column.add_child(_principle_label)

func _on_parent_resized() -> void:
	_update_layout()
	_set_reveal_progress(_reveal_progress)

func _update_layout() -> void:
	var safe_rect := Rect2(Vector2.ZERO, size)
	var parent_control := get_parent() as Control
	if parent_control != null:
		safe_rect = Rect2(Vector2.ZERO, parent_control.size)
		if parent_control.has_method("get_safe_rect"):
			safe_rect = parent_control.call("get_safe_rect")

	var available_width := maxf(safe_rect.size.x - 32.0, 1.0)
	_target_size.x = minf(_requested_width, available_width)
	_target_size.y = NOTIFICATION_HEIGHT
	_content_panel.custom_minimum_size = _target_size
	_content_panel.size = _target_size
	_principle_label.custom_minimum_size.x = maxf(_target_size.x - 52.0, 128.0)
	_principle_label.max_lines_visible = 2
	var vertical_inset := maxf(safe_rect.size.y * VERTICAL_CENTER_INSET_RATIO, HOME_CLEARANCE_INSET)
	if _display_edge == MinigameDefinitionType.DevelopmentNotificationEdge.TOP:
		_target_y = safe_rect.position.y + vertical_inset
	else:
		_target_y = safe_rect.end.y - vertical_inset - _target_size.y
	_target_y = clampf(
		_target_y,
		safe_rect.position.y + VERTICAL_SAFE_MARGIN,
		maxf(safe_rect.end.y - _target_size.y - VERTICAL_SAFE_MARGIN, safe_rect.position.y + VERTICAL_SAFE_MARGIN)
	)
	_center_x = safe_rect.position.x + safe_rect.size.x * 0.5
	position.y = _target_y

func _set_reveal_progress(progress: float) -> void:
	_reveal_progress = clampf(progress, 0.0, 1.0)
	var reveal_width := lerpf(_initial_container_width(), _target_size.x, _reveal_progress)
	_apply_reveal_width(reveal_width)

func _initial_container_width() -> float:
	return minf(INITIAL_CONTAINER_WIDTH, _target_size.x)

func _apply_reveal_width(reveal_width: float) -> void:
	var clipped_width := clampf(reveal_width, _initial_container_width(), _target_size.x)
	size = Vector2(clipped_width, _target_size.y)
	position = Vector2(_center_x - clipped_width * 0.5, _target_y)
	_background_panel.position = Vector2.ZERO
	_background_panel.size = size
	_content_clip.position = Vector2.ZERO
	_content_clip.size = size
	# The text keeps its final layout size; only the expanding rounded panel clips it.
	_content_panel.position = Vector2((clipped_width - _target_size.x) * 0.5, 0.0)
	_content_panel.size = _target_size
