extends Control
class_name IndividualResultView

const IndividualLevelResult = preload("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")

signal return_to_map_pressed

var _result_label: Label
var _description_label: Label
var _return_button: Button
var _result: IndividualLevelResult
var _host: Node
var _panel_style: StyleBoxFlat

func _ready() -> void:
	mouse_filter = Control.MOUSE_FILTER_STOP
	z_index = 50
	_result_label = get_node_or_null("CenterContainer/ResultPanel/MarginContainer/Content/ResultLabel") as Label
	_description_label = get_node_or_null("CenterContainer/ResultPanel/MarginContainer/Content/DescriptionLabel") as Label
	_return_button = get_node_or_null("CenterContainer/ResultPanel/MarginContainer/Content/ReturnButton") as Button
	var backdrop := get_node_or_null("Backdrop") as ColorRect
	if backdrop != null:
		backdrop.mouse_filter = Control.MOUSE_FILTER_STOP
	var panel := get_node_or_null("CenterContainer/ResultPanel") as PanelContainer
	if panel != null:
		_panel_style = StyleBoxFlat.new()
		_panel_style.bg_color = Color("#211a36")
		_panel_style.border_color = Color("#7955ad")
		_panel_style.set_border_width_all(2)
		_panel_style.set_corner_radius_all(24)
		_panel_style.content_margin_left = 32.0
		_panel_style.content_margin_right = 32.0
		_panel_style.content_margin_top = 28.0
		_panel_style.content_margin_bottom = 28.0
		panel.add_theme_stylebox_override("panel", _panel_style)
	if _result_label != null:
		_result_label.add_theme_font_size_override("font_size", 40)
		_result_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	if _description_label != null:
		_description_label.add_theme_font_size_override("font_size", 18)
		_description_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
		_description_label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	if _return_button != null:
		_return_button.custom_minimum_size = Vector2(280.0, 56.0)
		_return_button.add_theme_font_size_override("font_size", 18)
		_return_button.pressed.connect(_on_return_pressed)
	var viewport := get_viewport()
	if viewport != null and not viewport.size_changed.is_connected(_on_viewport_size_changed):
		viewport.size_changed.connect(_on_viewport_size_changed)
	_on_viewport_size_changed()
	_render_result()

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
	_result_label.text = "Aprobado" if passed else "No aprobado"
	_result_label.add_theme_color_override("font_color", Color("#83df9b") if passed else Color("#ff8989"))
	if _description_label != null:
		_description_label.text = "Regresa al mapa para continuar." if passed else "Regresa al mapa para intentarlo otra vez."

func _on_viewport_size_changed() -> void:
	if not is_inside_tree():
		return
	var viewport_size := get_viewport_rect().size
	var compact := viewport_size.y < 500.0 or viewport_size.x < 700.0
	var panel := get_node_or_null("CenterContainer/ResultPanel") as PanelContainer
	if panel != null:
		panel.custom_minimum_size = Vector2(minf(560.0, viewport_size.x - 28.0), minf(260.0 if compact else 300.0, viewport_size.y - 80.0))
	if _panel_style != null:
		_panel_style.content_margin_left = 14.0 if compact else 32.0
		_panel_style.content_margin_right = 14.0 if compact else 32.0
		_panel_style.content_margin_top = 12.0 if compact else 28.0
		_panel_style.content_margin_bottom = 12.0 if compact else 28.0
	if _result_label != null:
		_result_label.add_theme_font_size_override("font_size", 30 if compact else 40)
	if _description_label != null:
		_description_label.add_theme_font_size_override("font_size", 15 if compact else 18)
	if _return_button != null:
		_return_button.custom_minimum_size = Vector2(minf(300.0, viewport_size.x - 64.0), 44.0 if compact else 56.0)
		_return_button.add_theme_font_size_override("font_size", 16 if compact else 18)

func _on_return_pressed() -> void:
	return_to_map_pressed.emit()
	if _host != null:
		_host.request_home()
