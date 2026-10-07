extends Control
class_name RoundRecapView

const RoundRecapType = preload("res://addons/vial_minigame_framework/core/models/round_recap.gd")

signal continue_pressed

var _backdrop: ColorRect
var _panel: PanelContainer
var _round_label: Label
var _grid: GridContainer
var _continue_button: Button
var _panel_style: StyleBoxFlat
var _view_built := false
var _recap: RoundRecapType
var _recipient_names: Dictionary = {}
var _round_number := 1
var _total_rounds := 1
var _visible_rows: Array[String] = []

func _ready() -> void:
	mouse_filter = Control.MOUSE_FILTER_IGNORE
	z_index = 5
	_build_view()
	var viewport := get_viewport()
	if viewport != null and not viewport.size_changed.is_connected(_on_viewport_size_changed):
		viewport.size_changed.connect(_on_viewport_size_changed)
	_on_viewport_size_changed()
	_update_rows()

## Renders copied Host recap data as previous score, round change, and new total.
func render(
		recap: RoundRecapType,
		recipient_names: Dictionary,
		round_number: int,
		total_rounds: int
) -> void:
	_recap = recap.duplicate_snapshot() if recap != null else null
	_recipient_names = recipient_names.duplicate()
	_round_number = maxi(round_number, 1)
	_total_rounds = maxi(total_rounds, _round_number)
	_update_rows()

func get_visible_rows() -> Array[String]:
	return _visible_rows.duplicate()

func get_continue_button() -> Button:
	if _continue_button == null:
		_continue_button = get_node_or_null("Panel/Margins/Content/Actions/Continue") as Button
	return _continue_button

func _build_view() -> void:
	_backdrop = get_node_or_null("Backdrop") as ColorRect
	_panel = get_node_or_null("Panel") as PanelContainer
	_round_label = get_node_or_null("Panel/Margins/Content/Round") as Label
	_grid = get_node_or_null("Panel/Margins/Content/ScoreGrid") as GridContainer
	_continue_button = get_node_or_null("Panel/Margins/Content/Actions/Continue") as Button
	if _backdrop != null:
		_backdrop.color = Color("#100d1d")
		_backdrop.mouse_filter = Control.MOUSE_FILTER_IGNORE
	if _panel != null:
		_panel_style = StyleBoxFlat.new()
		_panel_style.bg_color = Color("#211d38")
		_panel_style.border_color = Color("#7756b7")
		_panel_style.set_border_width_all(2)
		_panel_style.set_corner_radius_all(22)
		_panel_style.content_margin_left = 30.0
		_panel_style.content_margin_top = 24.0
		_panel_style.content_margin_right = 30.0
		_panel_style.content_margin_bottom = 24.0
		_panel.add_theme_stylebox_override("panel", _panel_style)
		_panel.mouse_filter = Control.MOUSE_FILTER_IGNORE
	if _round_label != null:
		_round_label.add_theme_color_override("font_color", Color("#c9a6ff"))
		_round_label.add_theme_font_size_override("font_size", 20)
	if _grid != null:
		_grid.columns = 4
		_grid.add_theme_constant_override("h_separation", 18)
		_grid.add_theme_constant_override("v_separation", 14)
		for heading in ["Jugador", "Anterior", "Esta ronda", "Total"]:
			var label := _make_label(heading, 18, Color("#c9a6ff"), true)
			_grid.add_child(label)
		_view_built = true
	if _continue_button != null:
		_continue_button.text = "Continuar"
		_continue_button.custom_minimum_size = Vector2(190.0, 54.0)
		_continue_button.add_theme_font_size_override("font_size", 22)
		_continue_button.add_theme_color_override("font_color", Color.WHITE)
		_continue_button.add_theme_stylebox_override("normal", _button_style(Color("#7650bd")))
		_continue_button.add_theme_stylebox_override("hover", _button_style(Color("#8b63d4")))
		_continue_button.add_theme_stylebox_override("pressed", _button_style(Color("#5f3b9f")))
		if not _continue_button.pressed.is_connected(_on_continue_button_pressed):
			_continue_button.pressed.connect(_on_continue_button_pressed)

func refresh_layout(viewport_size: Vector2) -> void:
	if not is_inside_tree():
		return
	position = Vector2.ZERO
	size = viewport_size
	_layout_panel(viewport_size)

func _layout_panel(viewport_size: Vector2 = Vector2.ZERO) -> void:
	if not is_inside_tree():
		return
	if _panel == null:
		_panel = get_node_or_null("Panel") as PanelContainer
	if _panel == null:
		return
	var available := viewport_size if viewport_size != Vector2.ZERO else get_viewport_rect().size
	var compact := available.y < 500.0 or available.x < 700.0
	var horizontal_margin := 16.0 if compact else 40.0
	var top_reserve := 76.0 if compact else 0.0
	var bottom_margin := 8.0 if compact else 32.0
	var panel_size := Vector2(minf(980.0, available.x - horizontal_margin * 2.0), minf(570.0, available.y - top_reserve - bottom_margin))
	_panel.position = Vector2(
		(available.x - panel_size.x) * 0.5,
		top_reserve + maxf(0.0, (available.y - top_reserve - bottom_margin - panel_size.y) * 0.5)
	)
	_panel.size = panel_size
	if _panel_style != null:
		_panel_style.content_margin_top = 6.0 if compact else 24.0
		_panel_style.content_margin_bottom = 6.0 if compact else 24.0
	var margins := get_node_or_null("Panel/Margins") as MarginContainer
	if margins != null:
		margins.add_theme_constant_override("margin_left", 16 if compact else 26)
		margins.add_theme_constant_override("margin_top", 6 if compact else 22)
		margins.add_theme_constant_override("margin_right", 16 if compact else 26)
		margins.add_theme_constant_override("margin_bottom", 6 if compact else 22)
	var content := get_node_or_null("Panel/Margins/Content") as VBoxContainer
	if content != null:
		content.add_theme_constant_override("separation", 4 if compact else 12)
	var title := get_node_or_null("Panel/Margins/Content/Title") as Label
	if title != null:
		title.add_theme_font_size_override("font_size", 28 if compact else 38)
	if _round_label != null:
		_round_label.text = "RESUMEN DE RONDA  %d / %d" % [_round_number, _total_rounds]
		_round_label.add_theme_font_size_override("font_size", 16 if compact else 20)
	if _grid != null:
		_grid.add_theme_constant_override("h_separation", 8 if compact else 18)
		_grid.add_theme_constant_override("v_separation", 8 if compact else 14)
		for index in _grid.get_child_count():
			var cell := _grid.get_child(index) as Label
			if cell == null:
				continue
			cell.custom_minimum_size.y = 26.0 if compact else 48.0
			var font_sizes := [13, 14, 14, 16] if compact else [18, 22, 22, 24]
			cell.add_theme_font_size_override("font_size", font_sizes[index % 4])
	if _continue_button != null:
		_continue_button.custom_minimum_size = Vector2(150.0, 38.0) if compact else Vector2(190.0, 54.0)
		_continue_button.add_theme_font_size_override("font_size", 16 if compact else 22)

func _on_viewport_size_changed() -> void:
	if not is_inside_tree():
		return
	set_anchors_preset(Control.PRESET_TOP_LEFT)
	refresh_layout(get_viewport_rect().size)

func _update_rows() -> void:
	if _grid == null:
		_grid = get_node_or_null("Panel/Margins/Content/ScoreGrid") as GridContainer
	if _grid == null or not _view_built:
		return
	while _grid.get_child_count() > 4:
		_grid.get_child(4).free()
	_visible_rows.clear()
	if _recap == null or _recap.accumulated_after == null:
		return
	for after_total in _recap.accumulated_after.totals:
		var recipient_id: String = after_total.recipient_id
		var previous_total = _score_total(_recap.accumulated_before, recipient_id)
		var round_total = _score_total(_recap.round_scores, recipient_id)
		var display_name: String = str(_recipient_names.get(recipient_id, recipient_id))
		var previous_points: int = 0
		if previous_total != null:
			previous_points = previous_total.points
		var round_points: int = 0
		if round_total != null:
			round_points = round_total.points
		var row := "%s | %d | +%d | %d" % [display_name, previous_points, round_points, after_total.points]
		_visible_rows.append(row)
		_grid.add_child(_make_label(display_name, 20, Color.WHITE))
		_grid.add_child(_make_label(str(previous_points), 22, Color("#d8d3e8")))
		_grid.add_child(_make_label("+%d" % round_points, 22, Color("#64e39a")))
		_grid.add_child(_make_label(str(after_total.points), 24, Color("#ffdc73"), true))
	_layout_panel()

func _score_total(scoreboard, recipient_id: String):
	if scoreboard == null:
		return null
	return scoreboard.get_total(recipient_id)

func _make_label(value: String, font_size: int, color: Color, bold := false) -> Label:
	var label := Label.new()
	label.text = value
	label.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	label.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	label.custom_minimum_size = Vector2(0.0, 48.0)
	label.add_theme_font_size_override("font_size", font_size)
	label.add_theme_color_override("font_color", color)
	if bold:
		label.add_theme_color_override("font_shadow_color", Color(0.0, 0.0, 0.0, 0.5))
		label.add_theme_constant_override("shadow_offset_x", 1)
		label.add_theme_constant_override("shadow_offset_y", 2)
	return label

func _button_style(color: Color) -> StyleBoxFlat:
	var style := StyleBoxFlat.new()
	style.bg_color = color
	style.set_corner_radius_all(14)
	style.content_margin_left = 20.0
	style.content_margin_right = 20.0
	return style

func _on_continue_button_pressed() -> void:
	continue_pressed.emit()
