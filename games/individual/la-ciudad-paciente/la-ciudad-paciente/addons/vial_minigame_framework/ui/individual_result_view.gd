extends Control
class_name IndividualResultView

const IndividualLevelResult = preload("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")
const RESULT_BACKDROP_COLOR := Color("#291531")
const RESULT_BACKDROP_OPACITY := 0.46

signal return_to_map_pressed

var _result_label: Label
var _eyebrow_label: Label
var _description_label: Label
var _return_button: Button
var _result: IndividualLevelResult
var _host: Node
var _panel_style: StyleBoxFlat
var _backdrop: ColorRect
var _panel: PanelContainer
var _entrance_complete := false

func _ready() -> void:
	mouse_filter = Control.MOUSE_FILTER_STOP
	z_index = 4096
	z_as_relative = false
	_eyebrow_label = get_node_or_null("CenterContainer/ResultPanel/MarginContainer/Content/EyebrowLabel") as Label
	_result_label = get_node_or_null("CenterContainer/ResultPanel/MarginContainer/Content/ResultLabel") as Label
	_description_label = get_node_or_null("CenterContainer/ResultPanel/MarginContainer/Content/DescriptionLabel") as Label
	_return_button = get_node_or_null("CenterContainer/ResultPanel/MarginContainer/Content/ReturnButton") as Button
	_backdrop = get_node_or_null("Backdrop") as ColorRect
	if _backdrop != null:
		_backdrop.color = RESULT_BACKDROP_COLOR
		_backdrop.color.a = 0.0
		_backdrop.mouse_filter = Control.MOUSE_FILTER_STOP
	_panel = get_node_or_null("CenterContainer/ResultPanel") as PanelContainer
	if _panel != null:
		_panel_style = StyleBoxFlat.new()
		_panel_style.bg_color = Color("#FFFBFC")
		_panel_style.border_color = Color("#E6CDE8")
		_panel_style.set_border_width_all(1)
		_panel_style.set_corner_radius_all(24)
		_panel_style.content_margin_left = 32.0
		_panel_style.content_margin_right = 32.0
		_panel_style.content_margin_top = 28.0
		_panel_style.content_margin_bottom = 28.0
		_panel_style.shadow_color = Color(0.16, 0.08, 0.20, 0.12)
		_panel_style.shadow_size = 12
		_panel_style.shadow_offset = Vector2(0.0, 4.0)
		_panel.add_theme_stylebox_override("panel", _panel_style)
	if _eyebrow_label != null:
		_eyebrow_label.add_theme_font_size_override("font_size", 14)
		_eyebrow_label.add_theme_color_override("font_color", Color("#DB191B"))
		_eyebrow_label.add_theme_color_override("font_outline_color", Color.TRANSPARENT)
		_eyebrow_label.add_theme_constant_override("outline_size", 0)
		_eyebrow_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	if _result_label != null:
		_result_label.add_theme_font_size_override("font_size", 36)
		_result_label.add_theme_color_override("font_color", Color("#291531"))
		_result_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	if _description_label != null:
		_description_label.add_theme_font_size_override("font_size", 18)
		_description_label.add_theme_color_override("font_color", Color("#5F4A63"))
		_description_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
		_description_label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	if _return_button != null:
		_return_button.disabled = false
		_return_button.custom_minimum_size = Vector2(280.0, 56.0)
		_return_button.add_theme_font_size_override("font_size", 18)
		return_button_style(_return_button, "normal", Color("#DB191B"))
		return_button_style(_return_button, "hover", Color("#F05254"))
		return_button_style(_return_button, "pressed", Color("#9F111A"))
		return_button_style(_return_button, "focus", Color("#DB191B"), Color("#9B5AA1"))
		_return_button.add_theme_color_override("font_color", Color("#FFFBFC"))
		_return_button.add_theme_color_override("font_hover_color", Color("#FFFBFC"))
		_return_button.add_theme_color_override("font_pressed_color", Color("#FFFBFC"))
		_return_button.add_theme_color_override("font_focus_color", Color("#FFFBFC"))
		_return_button.pressed.connect(_on_return_pressed)
	var viewport := get_viewport()
	if viewport != null and not viewport.size_changed.is_connected(_on_viewport_size_changed):
		viewport.size_changed.connect(_on_viewport_size_changed)
	_on_viewport_size_changed()
	_render_result()
	call_deferred("_play_entrance_animation")

func return_button_style(button: Button, state: String, color: Color, border_color: Color = Color.TRANSPARENT) -> void:
	var style := StyleBoxFlat.new()
	style.bg_color = color
	style.set_corner_radius_all(16)
	style.set_border_width_all(2 if border_color != Color.TRANSPARENT else 0)
	style.border_color = border_color
	style.content_margin_left = 24.0
	style.content_margin_right = 24.0
	style.content_margin_top = 12.0
	style.content_margin_bottom = 12.0
	button.add_theme_stylebox_override(state, style)

func _play_entrance_animation() -> void:
	if not is_inside_tree():
		return
	var frame_exit_duration: float = _host.get_shared_component_transition_duration() if _host != null and _host.has_method("get_shared_component_transition_duration") else 0.3
	if _backdrop != null:
		_backdrop.color.a = 0.0
	if _panel != null:
		_panel.pivot_offset = _panel.size * 0.5
		_panel.scale = Vector2(0.94, 0.94)
		_panel.modulate.a = 0.0
	var tween := create_tween()
	tween.set_parallel(true)
	tween.set_trans(Tween.TRANS_CUBIC)
	tween.set_ease(Tween.EASE_OUT)
	if _backdrop != null:
		tween.tween_property(_backdrop, "color:a", RESULT_BACKDROP_OPACITY, 0.22).set_delay(frame_exit_duration)
	if _panel != null:
		tween.tween_property(_panel, "modulate:a", 1.0, 0.26)
		tween.tween_property(_panel, "scale", Vector2.ONE, 0.34)
	tween.finished.connect(_on_entrance_animation_finished)

func _on_entrance_animation_finished() -> void:
	_entrance_complete = true

## Displays the terminal individual level result.
func render(result: IndividualLevelResult) -> void:
	_result = result.duplicate_snapshot() if result != null else null
	_render_result()

func bind_to_host(host: Node) -> void:
	_host = host

func get_visible_text() -> String:
	if _result_label == null:
		_result_label = get_node_or_null("CenterContainer/ResultPanel/MarginContainer/Content/ResultLabel") as Label
	return "" if _result_label == null else _result_label.text

func get_result() -> IndividualLevelResult:
	if _result == null:
		return null
	return _result.duplicate_snapshot()

func get_return_button() -> Button:
	if _return_button == null:
		_return_button = get_node_or_null("CenterContainer/ResultPanel/MarginContainer/Content/ReturnButton") as Button
	return _return_button

func _render_result() -> void:
	if _result_label == null:
		_result_label = get_node_or_null("CenterContainer/ResultPanel/MarginContainer/Content/ResultLabel") as Label
	if _description_label == null:
		_description_label = get_node_or_null("CenterContainer/ResultPanel/MarginContainer/Content/DescriptionLabel") as Label
	if _result_label == null:
		return
	var passed := _result != null and _result.passed
	_result_label.text = "Nivel aprobado" if passed else "Nivel no aprobado"
	if _description_label != null:
		_description_label.text = "Superaste este nivel. Regresa al mapa para continuar." if passed else "Aún no alcanzaste los puntos necesarios. Regresa al mapa para intentarlo otra vez."

func _on_viewport_size_changed() -> void:
	if not is_inside_tree():
		return
	var viewport_size := get_viewport_rect().size
	var compact := viewport_size.y < 500.0 or viewport_size.x < 700.0
	if _panel != null:
		_panel.custom_minimum_size = Vector2(minf(560.0, viewport_size.x - 28.0), minf(280.0 if compact else 320.0, viewport_size.y - 80.0))
	if _panel_style != null:
		_panel_style.content_margin_left = 14.0 if compact else 32.0
		_panel_style.content_margin_right = 14.0 if compact else 32.0
		_panel_style.content_margin_top = 12.0 if compact else 28.0
		_panel_style.content_margin_bottom = 12.0 if compact else 28.0
	if _result_label != null:
		_result_label.add_theme_font_size_override("font_size", 28 if compact else 36)
	if _eyebrow_label != null:
		_eyebrow_label.add_theme_font_size_override("font_size", 12 if compact else 14)
	if _description_label != null:
		_description_label.add_theme_font_size_override("font_size", 15 if compact else 18)
	if _return_button != null:
		_return_button.custom_minimum_size = Vector2(minf(320.0, viewport_size.x - 64.0), 44.0 if compact else 56.0)
		_return_button.add_theme_font_size_override("font_size", 16 if compact else 18)

func _on_return_pressed() -> void:
	if not _entrance_complete:
		return
	return_to_map_pressed.emit()
	if _host != null and _host.has_method("request_individual_result_home"):
		_host.call("request_individual_result_home")
