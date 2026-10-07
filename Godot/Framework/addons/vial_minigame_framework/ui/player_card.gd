extends Control
class_name PlayerCard

const MinigameConnector = preload("res://addons/vial_minigame_framework/connector/minigame_connector.gd")

@export var player_id: String = ""
@export var normal_color: Color = Color("#6f50b8")
@export var active_color: Color = Color("#f5ca53")
@export var normal_text_color: Color = Color("#ffffff")
@export var active_text_color: Color = Color("#2b2144")
@export var transition_duration: float = 0.18

var _profile_content: Control
var _background: ColorRect
var _display_label: Label
var _points_label: Label
var _turn_connector: MinigameConnector
var _transition_tween: Tween
var _is_lit := false
var _visual_color := Color("#6f50b8")
var _visual_text_color := Color("#ffffff")
var _display_name := ""
var _points := 0
var _text_rotation := 0.0
var _profile_size := Vector2(220.0, 144.0)

func _ready() -> void:
	_profile_content = get_node_or_null("ProfileContent") as Control
	_background = get_node_or_null("ProfileContent/Background") as ColorRect
	_display_label = get_node_or_null("ProfileContent/DisplayName") as Label
	_points_label = get_node_or_null("ProfileContent/Points") as Label
	_visual_color = normal_color
	_apply_visual_color(_visual_color)
	_apply_text_color(normal_text_color)
	_apply_profile_geometry()
	_apply_typography()
	_apply_display_name()
	_apply_points()
	_apply_text_rotation()

func set_display_name(display_name: String) -> void:
	_display_name = display_name
	_apply_display_name()

func get_display_name() -> String:
	return _display_name

## Sets the unrotated profile panel size; the visible tag rotates as one unit.
func set_profile_size(profile_size: Vector2) -> void:
	_profile_size = Vector2(maxf(0.0, profile_size.x), maxf(0.0, profile_size.y))
	_apply_profile_geometry()
	_apply_typography()
	_apply_text_rotation()

func set_text_rotation(rotation_radians: float) -> void:
	_text_rotation = rotation_radians
	_apply_profile_geometry()

func get_text_rotation() -> float:
	return _text_rotation

## Updates the visible score supplied by the consumer's shared session view.
func set_points(points: int) -> void:
	if points < 0:
		points = 0
	if _points_label == null:
		_points_label = get_node_or_null("ProfileContent/Points") as Label
	_points = points
	_apply_points()

func get_points() -> int:
	return _points

## Subscribes the card to the shared Host-selected active player signal.
func bind_to_connector(connector: MinigameConnector) -> void:
	if connector == null:
		return
	_turn_connector = connector
	connector.active_player_changed.connect(_on_active_player_changed)
	_on_active_player_changed(connector.get_active_player_id())

func is_lit() -> bool:
	return _is_lit

func get_visual_color() -> Color:
	return _visual_color

func _on_active_player_changed(active_player_id: String) -> void:
	_set_lit(active_player_id == player_id and not player_id.is_empty())

func _set_lit(lit: bool) -> void:
	_is_lit = lit
	var target_color := active_color if lit else normal_color
	var target_text := active_text_color if lit else normal_text_color
	if _transition_tween != null:
		_transition_tween.kill()
	if transition_duration <= 0.0 or not is_inside_tree():
		_apply_visual_color(target_color)
		_apply_text_color(target_text)
		return
	_transition_tween = create_tween()
	_transition_tween.tween_method(_apply_visual_color, _visual_color, target_color, transition_duration)
	_transition_tween.parallel().tween_method(_apply_text_color, _visual_text_color, target_text, transition_duration)

func _apply_visual_color(color: Color) -> void:
	_visual_color = color
	if _background != null:
		_background.color = color

func _apply_text_color(color: Color) -> void:
	_visual_text_color = color
	for label in [_display_label, _points_label]:
		if label != null:
			label.add_theme_color_override("font_color", color)

func _apply_typography() -> void:
	var name_font_size := int(round(clampf(_profile_size.x * 0.13, 14.0, 32.0)))
	if _display_label != null:
		_display_label.add_theme_font_size_override("font_size", name_font_size)
	if _points_label != null:
		_points_label.add_theme_font_size_override("font_size", maxi(13, name_font_size - 4))

func _apply_display_name() -> void:
	if _display_label != null:
		_display_label.text = _display_name

func _apply_points() -> void:
	if _points_label != null:
		_points_label.text = str(_points)

func _apply_text_rotation() -> void:
	if _profile_content != null:
		_profile_content.pivot_offset = _profile_size * 0.5
		_profile_content.rotation = _text_rotation

func _apply_profile_geometry() -> void:
	var cosine := absf(cos(_text_rotation))
	var sine := absf(sin(_text_rotation))
	var visual_size := Vector2(
		cosine * _profile_size.x + sine * _profile_size.y,
		sine * _profile_size.x + cosine * _profile_size.y
	)
	size = visual_size
	if _profile_content == null:
		return
	_profile_content.set_anchors_preset(Control.PRESET_TOP_LEFT)
	_profile_content.position = (visual_size - _profile_size) * 0.5
	_profile_content.size = _profile_size
	_profile_content.pivot_offset = _profile_size * 0.5
	_profile_content.rotation = _text_rotation

func _notification(what: int) -> void:
	if what == NOTIFICATION_RESIZED:
		_apply_typography()
		_apply_text_rotation()
