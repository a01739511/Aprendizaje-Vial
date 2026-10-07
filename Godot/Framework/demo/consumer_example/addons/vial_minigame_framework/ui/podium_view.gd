extends Control
class_name PodiumView

const PodiumResultType = preload("res://addons/vial_minigame_framework/core/models/podium_result.gd")

var _backdrop: ColorRect
var _panel: PanelContainer
var _title_label: Label
var _subtitle_label: Label
var _entries_container: VBoxContainer
var _podium: PodiumResultType
var _entry_texts: Array[String] = []
var _panel_style: StyleBoxFlat

func _ready() -> void:
	mouse_filter = Control.MOUSE_FILTER_IGNORE
	z_index = 5
	_backdrop = get_node_or_null("Backdrop") as ColorRect
	_panel = get_node_or_null("Panel") as PanelContainer
	_title_label = get_node_or_null("Panel/Margins/Content/Title") as Label
	_subtitle_label = get_node_or_null("Panel/Margins/Content/Subtitle") as Label
	_entries_container = get_node_or_null("Panel/Margins/Content/Entries") as VBoxContainer
	if _backdrop != null:
		_backdrop.color = Color("#100d1d")
		_backdrop.mouse_filter = Control.MOUSE_FILTER_IGNORE
	if _panel != null:
		_panel_style = StyleBoxFlat.new()
		_panel_style.bg_color = Color("#211d38")
		_panel_style.border_color = Color("#7756b7")
		_panel_style.set_border_width_all(2)
		_panel_style.set_corner_radius_all(22)
		_panel_style.content_margin_left = 28.0
		_panel_style.content_margin_top = 20.0
		_panel_style.content_margin_right = 28.0
		_panel_style.content_margin_bottom = 20.0
		_panel.add_theme_stylebox_override("panel", _panel_style)
		_panel.mouse_filter = Control.MOUSE_FILTER_IGNORE
	if _title_label != null:
		_title_label.add_theme_color_override("font_color", Color.WHITE)
		_title_label.add_theme_font_size_override("font_size", 38)
	if _subtitle_label != null:
		_subtitle_label.add_theme_color_override("font_color", Color("#c9a6ff"))
		_subtitle_label.add_theme_font_size_override("font_size", 19)
	if _entries_container != null:
		_entries_container.add_theme_constant_override("separation", 12)
	var viewport := get_viewport()
	if viewport != null and not viewport.size_changed.is_connected(_on_viewport_size_changed):
		viewport.size_changed.connect(_on_viewport_size_changed)
	_on_viewport_size_changed()
	_update_title_and_rows()

## Renders a defensive copy of the Host's final ranking.
func render(podium: PodiumResultType) -> void:
	_podium = podium.duplicate_snapshot() if podium != null else null
	_update_title_and_rows()

func refresh_layout(viewport_size: Vector2) -> void:
	if not is_inside_tree():
		return
	position = Vector2.ZERO
	size = viewport_size
	_layout_panel(viewport_size)

func get_title_text() -> String:
	if _title_label == null:
		_title_label = get_node_or_null("Panel/Margins/Content/Title") as Label
	return "" if _title_label == null else _title_label.text

## Returns each visible row in the same order as the Host ranking.
func get_visible_entry_texts() -> Array[String]:
	return _entry_texts.duplicate()

func get_podium() -> PodiumResultType:
	if _podium == null:
		return null
	return _podium.duplicate_snapshot()

func _update_title_and_rows() -> void:
	if _title_label == null:
		_title_label = get_node_or_null("Panel/Margins/Content/Title") as Label
	if _subtitle_label == null:
		_subtitle_label = get_node_or_null("Panel/Margins/Content/Subtitle") as Label
	if _entries_container == null:
		_entries_container = get_node_or_null("Panel/Margins/Content/Entries") as VBoxContainer
	if _title_label != null:
		_title_label.text = "Podio final"
	if _subtitle_label != null:
		_subtitle_label.text = "Puntuación acumulada de la actividad"
	if _entries_container == null:
		return
	for child in _entries_container.get_children():
		child.free()
	_entry_texts.clear()
	if _podium == null:
		return
	for entry in _podium.entries:
		_entry_texts.append(_format_entry(entry))
		_entries_container.add_child(_create_entry_row(entry))
	if is_inside_tree():
		_layout_panel()

func _create_entry_row(entry) -> PanelContainer:
	var row := PanelContainer.new()
	row.name = "Rank%d" % entry.rank
	row.custom_minimum_size = Vector2(0.0, 66.0)
	row.mouse_filter = Control.MOUSE_FILTER_IGNORE
	var style := StyleBoxFlat.new()
	style.bg_color = _rank_color(entry.rank)
	style.set_corner_radius_all(14)
	style.content_margin_left = 16.0
	style.content_margin_top = 8.0
	style.content_margin_right = 16.0
	style.content_margin_bottom = 8.0
	row.add_theme_stylebox_override("panel", style)
	var layout := HBoxContainer.new()
	layout.add_theme_constant_override("separation", 18)
	layout.mouse_filter = Control.MOUSE_FILTER_IGNORE
	row.add_child(layout)
	var rank_label := Label.new()
	rank_label.text = "%d.º" % entry.rank
	rank_label.custom_minimum_size.x = 68.0
	rank_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	rank_label.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	rank_label.add_theme_font_size_override("font_size", 28)
	rank_label.add_theme_color_override("font_color", Color("#ffe190"))
	rank_label.mouse_filter = Control.MOUSE_FILTER_IGNORE
	layout.add_child(rank_label)
	var text_column := VBoxContainer.new()
	text_column.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	text_column.add_theme_constant_override("separation", 2)
	text_column.mouse_filter = Control.MOUSE_FILTER_IGNORE
	layout.add_child(text_column)
	var name_label := Label.new()
	name_label.text = entry.display_name
	name_label.add_theme_font_size_override("font_size", 22)
	name_label.add_theme_color_override("font_color", Color.WHITE)
	name_label.mouse_filter = Control.MOUSE_FILTER_IGNORE
	text_column.add_child(name_label)
	var member_label := Label.new()
	member_label.text = ", ".join(entry.member_names)
	member_label.visible = not member_label.text.is_empty() and member_label.text != entry.display_name
	member_label.add_theme_font_size_override("font_size", 16)
	member_label.add_theme_color_override("font_color", Color("#d8d3e8"))
	member_label.mouse_filter = Control.MOUSE_FILTER_IGNORE
	text_column.add_child(member_label)
	var points_label := Label.new()
	points_label.text = "%d puntos" % entry.points
	points_label.custom_minimum_size.x = 112.0
	points_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_RIGHT
	points_label.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	points_label.add_theme_font_size_override("font_size", 24)
	points_label.add_theme_color_override("font_color", Color("#ffdc73"))
	points_label.mouse_filter = Control.MOUSE_FILTER_IGNORE
	layout.add_child(points_label)
	return row

func _layout_panel(viewport_size: Vector2 = Vector2.ZERO) -> void:
	if not is_inside_tree():
		return
	if _panel == null:
		_panel = get_node_or_null("Panel") as PanelContainer
	if _panel == null:
		return
	var available := viewport_size if viewport_size != Vector2.ZERO else get_viewport_rect().size
	var compact := available.y < 500.0 or available.x < 700.0
	var horizontal_margin := 16.0 if compact else 36.0
	var top_reserve := 76.0 if compact else 0.0
	var bottom_margin := 8.0 if compact else 36.0
	var panel_size := Vector2(minf(980.0, available.x - horizontal_margin * 2.0), minf(620.0, available.y - top_reserve - bottom_margin))
	_panel.position = Vector2(
		(available.x - panel_size.x) * 0.5,
		top_reserve + maxf(0.0, (available.y - top_reserve - bottom_margin - panel_size.y) * 0.5)
	)
	_panel.size = panel_size
	if _panel_style != null:
		_panel_style.content_margin_top = 6.0 if compact else 20.0
		_panel_style.content_margin_bottom = 6.0 if compact else 20.0
	var margins := get_node_or_null("Panel/Margins") as MarginContainer
	if margins != null:
		margins.add_theme_constant_override("margin_left", 14 if compact else 24)
		margins.add_theme_constant_override("margin_top", 6 if compact else 18)
		margins.add_theme_constant_override("margin_right", 14 if compact else 24)
		margins.add_theme_constant_override("margin_bottom", 6 if compact else 18)
	var content := get_node_or_null("Panel/Margins/Content") as VBoxContainer
	if content != null:
		content.add_theme_constant_override("separation", 6 if compact else 12)
	if _title_label != null:
		_title_label.add_theme_font_size_override("font_size", 28 if compact else 38)
	if _subtitle_label != null:
		_subtitle_label.add_theme_font_size_override("font_size", 15 if compact else 19)
	if _entries_container != null:
		_entries_container.add_theme_constant_override("separation", 6 if compact else 12)
		for row in _entries_container.get_children():
			row.custom_minimum_size.y = 44.0 if compact else 66.0
			var layout := row.get_child(0) as HBoxContainer
			if layout == null:
				continue
			(layout.get_child(0) as Label).add_theme_font_size_override("font_size", 18 if compact else 28)
			var text_column := layout.get_child(1) as VBoxContainer
			(text_column.get_child(0) as Label).add_theme_font_size_override("font_size", 16 if compact else 22)
			(text_column.get_child(1) as Label).add_theme_font_size_override("font_size", 12 if compact else 16)
			var points_label := layout.get_child(2) as Label
			points_label.custom_minimum_size.x = 88.0 if compact else 112.0
			points_label.add_theme_font_size_override("font_size", 15 if compact else 24)

func _on_viewport_size_changed() -> void:
	if not is_inside_tree():
		return
	set_anchors_preset(Control.PRESET_TOP_LEFT)
	refresh_layout(get_viewport_rect().size)

func _rank_color(rank: int) -> Color:
	if rank == 1:
		return Color("#4c3a1f")
	if rank == 2:
		return Color("#35344a")
	if rank == 3:
		return Color("#46302b")
	return Color("#302b45")

func _format_entry(entry) -> String:
	return "%d. %s [%s] — %d pts · %s" % [entry.rank, entry.display_name, entry.recipient_id, entry.points, ", ".join(entry.member_names)]
