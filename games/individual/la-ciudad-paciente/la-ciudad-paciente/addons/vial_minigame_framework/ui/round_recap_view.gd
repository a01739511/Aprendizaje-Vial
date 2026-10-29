extends Control
class_name RoundRecapView

const RoundRecapType = preload("res://addons/vial_minigame_framework/core/models/round_recap.gd")
const DEFAULT_PLAYER_TEXTURES := {
	"P1": preload("res://addons/vial_minigame_framework/ui/assets/podium/player_j1.png"),
	"P2": preload("res://addons/vial_minigame_framework/ui/assets/podium/player_j2.png"),
	"P3": preload("res://addons/vial_minigame_framework/ui/assets/podium/player_j3.png"),
	"P4": preload("res://addons/vial_minigame_framework/ui/assets/podium/player_j4.png"),
}
const PATTERN_TEXTURES: Array[Texture2D] = [
	preload("res://addons/vial_minigame_framework/ui/assets/podium/android/pattern/podium_pattern_desafio.png"),
	preload("res://addons/vial_minigame_framework/ui/assets/podium/android/pattern/podium_pattern_enfoque.png"),
	preload("res://addons/vial_minigame_framework/ui/assets/podium/android/pattern/podium_pattern_accion.png"),
	preload("res://addons/vial_minigame_framework/ui/assets/podium/android/pattern/podium_pattern_resultados.png"),
]
const CHROMA_KEY_SHADER = preload("res://addons/vial_minigame_framework/ui/assets/podium_chroma_key.gdshader")
const HOME_RESERVED_HEIGHT := 72.0
const SCORE_COUNT_DURATION := 1.25
const ROW_EXIT_DURATION := 0.16
const ROW_SHIFT_DURATION := 0.18
const ROW_ENTER_DURATION := 0.16
const RESULT_HOLD_DURATION := 2.0
const BACKGROUND_COLOR := Color("#100d1d")
const PATTERN_TILE_COLOR := Color("#621A66")
const PATTERN_TILE_OPACITY := 0.13
const PATTERN_PURPLE_TINT := Color("#9B5AA1")
const PATTERN_RED_TINT := Color("#F05254")
const PATTERN_OPACITY := 0.3888
const BRAND_RED := Color("#D71920")
const BRAND_PLUM := Color("#342345")
const PANEL_CREAM := Color("#FFF9F5")

signal sequence_completed

var _backdrop: ColorRect
var _panel: PanelContainer
var _round_label: Label
var _rows_root: Control
var _header_row: HBoxContainer
var _panel_style: StyleBoxFlat
var _view_built := false
var _sequence_started := false
var _rows_moved := false
var _home_pointer_captured := false
var _home_touch_index := -1
var _compact := false
var _recap: RoundRecapType
var _host: Node
var _recipient_names: Dictionary = {}
var _round_number := 1
var _total_rounds := 1
var _game_display_name := ""
var _visible_rows: Array[String] = []
var _row_records: Array[Dictionary] = []
var _start_order: Array[Dictionary] = []
var _final_order: Array[Dictionary] = []
var _pattern_textures: Array[Texture2D] = []
var _pattern_tile_style: StyleBoxFlat

func _ready() -> void:
	# The recap has no interactive content; never let its full-screen root block the Host's house.
	mouse_filter = Control.MOUSE_FILTER_IGNORE
	z_index = 5
	_pattern_textures = _build_pattern_textures()
	_pattern_tile_style = StyleBoxFlat.new()
	_pattern_tile_style.bg_color = Color(PATTERN_TILE_COLOR, PATTERN_TILE_OPACITY)
	_pattern_tile_style.set_corner_radius_all(11)
	_build_view()
	var viewport := get_viewport()
	if viewport != null and not viewport.size_changed.is_connected(_on_viewport_size_changed):
		viewport.size_changed.connect(_on_viewport_size_changed)
	_on_viewport_size_changed()
	_update_rows()
	queue_redraw()
	call_deferred("_start_recap_sequence")

func _draw() -> void:
	if size.x <= 0.0 or size.y <= 0.0:
		return
	draw_rect(Rect2(Vector2.ZERO, size), BACKGROUND_COLOR, true)
	_draw_background_pattern()

func _draw_background_pattern() -> void:
	if _pattern_textures.is_empty():
		return
	var tile_size := 92.0
	var icon_size := tile_size * 0.48
	var columns := ceili(size.x / tile_size) + 2
	var rows := ceili(size.y / tile_size) + 2
	for row in rows:
		for column in range(-1, columns):
			var left := float(column) * tile_size + (tile_size * 0.5 if row % 2 != 0 else 0.0)
			var top := float(row) * tile_size - tile_size * 0.15
			var texture := _pattern_textures[posmod(row * columns + column, _pattern_textures.size())]
			var tint := PATTERN_RED_TINT if posmod(row + column, 5) == 0 else PATTERN_PURPLE_TINT
			var background_rect := Rect2(
				left + tile_size * 0.12,
				top + tile_size * 0.12,
				tile_size * 0.70,
				tile_size * 0.70
			)
			draw_style_box(_pattern_tile_style, background_rect)
			var tile_rect := Rect2(
				left + (tile_size - icon_size) * 0.5,
				top + (tile_size - icon_size) * 0.5,
				icon_size,
				icon_size
			)
			draw_texture_rect(texture, tile_rect, false, Color(tint, PATTERN_OPACITY))

func _build_pattern_textures() -> Array[Texture2D]:
	var textures: Array[Texture2D] = []
	for source_texture in PATTERN_TEXTURES:
		if source_texture == null:
			continue
		var image := source_texture.get_image()
		if image == null or image.is_empty():
			continue
		image.convert(Image.FORMAT_RGBA8)
		for y in image.get_height():
			for x in image.get_width():
				var source_color := image.get_pixel(x, y)
				image.set_pixel(x, y, Color(1.0, 1.0, 1.0, source_color.a))
		textures.append(ImageTexture.create_from_image(image))
	return textures

## Renders a copied Host recap. Totals count up and rows settle into the new standings.
func render(
		recap: RoundRecapType,
		recipient_names: Dictionary,
		round_number: int,
		total_rounds: int,
		game_display_name: String = ""
) -> void:
	_recap = recap.duplicate_snapshot() if recap != null else null
	_recipient_names = recipient_names.duplicate()
	_round_number = maxi(round_number, 1)
	_total_rounds = maxi(total_rounds, _round_number)
	_game_display_name = game_display_name.strip_edges()
	if _round_label != null:
		_round_label.text = _format_round_label()
	_update_rows()

func get_visible_rows() -> Array[String]:
	return _visible_rows.duplicate()

func bind_to_host(host: Node) -> void:
	_host = host
	_update_rows()

## Routes the house gesture before normal GUI hit-testing, even while a full-screen recap is visible.
func _input(event: InputEvent) -> void:
	if _home_pointer_captured:
		if event is InputEventMouseButton and event.button_index == MOUSE_BUTTON_LEFT and not event.pressed:
			_release_home_pointer()
			get_viewport().set_input_as_handled()
		elif event is InputEventScreenTouch and not event.pressed and event.index == _home_touch_index:
			_release_home_pointer()
			get_viewport().set_input_as_handled()
		return
	if event is InputEventMouseButton and event.button_index == MOUSE_BUTTON_LEFT and event.pressed:
		if _event_hits_home(event.position):
			_capture_home_pointer(-1)
			get_viewport().set_input_as_handled()
	elif event is InputEventScreenTouch and event.pressed:
		if _event_hits_home(event.position):
			_capture_home_pointer(event.index)
			get_viewport().set_input_as_handled()

func _event_hits_home(viewport_position: Vector2) -> bool:
	if _host == null or not _host.has_method("get_home_hold_control"):
		return false
	var home := _host.call("get_home_hold_control") as Control
	if not is_instance_valid(home) or not home.is_visible_in_tree() or home.modulate.a <= 0.05:
		return false
	var local_position := home.get_global_transform_with_canvas().affine_inverse() * viewport_position
	return Rect2(Vector2.ZERO, home.size).has_point(local_position)

func _capture_home_pointer(touch_index: int) -> void:
	if _host == null or not _host.has_method("get_home_hold_control"):
		return
	var home := _host.call("get_home_hold_control") as Control
	if not is_instance_valid(home):
		return
	_home_pointer_captured = true
	_home_touch_index = touch_index
	if home.has_method("press_home"):
		home.call("press_home")

func _release_home_pointer() -> void:
	_home_pointer_captured = false
	_home_touch_index = -1
	if _host == null or not _host.has_method("get_home_hold_control"):
		return
	var home := _host.call("get_home_hold_control") as Control
	if is_instance_valid(home) and home.has_method("release_home"):
		home.call("release_home")

func _build_view() -> void:
	if _view_built:
		return
	_backdrop = get_node_or_null("Backdrop") as ColorRect
	_panel = get_node_or_null("Panel") as PanelContainer
	_round_label = get_node_or_null("Panel/Margins/Content/Round") as Label
	_rows_root = get_node_or_null("Panel/Margins/Content/ScoreGrid") as Control
	if _backdrop != null:
		_backdrop.visible = false
		_backdrop.mouse_filter = Control.MOUSE_FILTER_IGNORE
	if _panel != null:
		_panel_style = StyleBoxFlat.new()
		_panel_style.bg_color = PANEL_CREAM
		_panel_style.border_color = BRAND_RED
		_panel_style.set_border_width_all(3)
		_panel_style.set_corner_radius_all(26)
		_panel.add_theme_stylebox_override("panel", _panel_style)
		_panel.mouse_filter = Control.MOUSE_FILTER_IGNORE
	var title := get_node_or_null("Panel/Margins/Content/Title") as Label
	if title != null:
		title.add_theme_color_override("font_color", BRAND_PLUM)
	if _round_label != null:
		_round_label.add_theme_color_override("font_color", BRAND_RED)
	var separator := get_node_or_null("Panel/Margins/Content/Separator") as HSeparator
	if separator != null:
		var line := StyleBoxLine.new()
		line.color = Color("#D9C5DE")
		line.thickness = 2
		separator.add_theme_stylebox_override("separator", line)
	if _rows_root != null:
		_rows_root.mouse_filter = Control.MOUSE_FILTER_IGNORE
		_rows_root.clip_contents = true
		_rows_root.size_flags_vertical = Control.SIZE_EXPAND_FILL
		_header_row = HBoxContainer.new()
		_header_row.name = "ColumnHeaders"
		_header_row.mouse_filter = Control.MOUSE_FILTER_IGNORE
		_header_row.add_theme_constant_override("separation", 8)
		_rows_root.add_child(_header_row)
		for heading in ["Jugador", "Anterior", "Esta ronda", "Acumulado"]:
			var label := _make_label(heading, 14, Color("#70417A"), true)
			_configure_column(label, _column_ratio(_header_row.get_child_count()))
			_header_row.add_child(label)
	_view_built = _rows_root != null

func refresh_layout(viewport_size: Vector2) -> void:
	if not is_inside_tree():
		return
	position = Vector2.ZERO
	size = viewport_size
	_layout_panel(viewport_size)

func _layout_panel(viewport_size: Vector2 = Vector2.ZERO) -> void:
	if not is_inside_tree() or _panel == null:
		return
	var available := viewport_size if viewport_size != Vector2.ZERO else get_viewport_rect().size
	_compact = available.y < 620.0 or available.x < 900.0
	var horizontal_margin := 12.0 if _compact else 40.0
	var top_margin := 10.0 if _compact else 24.0
	var bottom_reserve := HOME_RESERVED_HEIGHT
	var panel_size := Vector2(
		maxf(1.0, minf(980.0 if _compact else 1360.0, available.x - horizontal_margin * 2.0)),
		maxf(1.0, minf(580.0 if _compact else 650.0, available.y - top_margin - bottom_reserve))
	)
	_panel.position = Vector2(
		(available.x - panel_size.x) * 0.5,
		top_margin + maxf(0.0, (available.y - top_margin - bottom_reserve - panel_size.y) * 0.5)
	)
	_panel.size = panel_size
	var margins := get_node_or_null("Panel/Margins") as MarginContainer
	if margins != null:
		margins.add_theme_constant_override("margin_left", 16 if _compact else 34)
		margins.add_theme_constant_override("margin_top", 8 if _compact else 24)
		margins.add_theme_constant_override("margin_right", 16 if _compact else 34)
		margins.add_theme_constant_override("margin_bottom", 8 if _compact else 24)
	var content := get_node_or_null("Panel/Margins/Content") as VBoxContainer
	if content != null:
		content.add_theme_constant_override("separation", 6 if _compact else 14)
	var title := get_node_or_null("Panel/Margins/Content/Title") as Label
	if title != null:
		title.add_theme_font_size_override("font_size", 28 if _compact else 42)
	if _round_label != null:
		_round_label.text = _format_round_label()
		_round_label.add_theme_font_size_override("font_size", 16 if _compact else 22)
	if _rows_root != null:
		_rows_root.custom_minimum_size.y = _minimum_rows_height()
		if _header_row != null:
			for index in _header_row.get_child_count():
				var heading := _header_row.get_child(index) as Label
				if heading != null:
					heading.text = _heading_text(index)
					heading.add_theme_font_size_override("font_size", 10 if _compact else 15)
		for record in _row_records:
			var name_label := record.name_label as Label
			var members_label := record.members_label as Label
			var participant_cell := record.participant_cell as HBoxContainer
			var avatar_row := record.avatar_row as HBoxContainer
			if participant_cell != null:
				participant_cell.custom_minimum_size.x = 48.0 if _compact else 66.0
			if avatar_row != null:
				avatar_row.add_theme_constant_override("separation", -7 if _compact else -12)
				for avatar in avatar_row.get_children():
					var image := avatar as TextureRect
					if image != null:
						image.custom_minimum_size = Vector2(34.0, 48.0) if _compact else Vector2(56.0, 78.0)
			if name_label != null:
				name_label.add_theme_font_size_override("font_size", 14 if _compact else 20)
			if members_label != null:
				members_label.add_theme_font_size_override("font_size", 9 if _compact else 13)
			(record.previous_label as Label).add_theme_font_size_override("font_size", 15 if _compact else 22)
			(record.round_score_label as Label).add_theme_font_size_override("font_size", 15 if _compact else 22)
			(record.total_label as Label).add_theme_font_size_override("font_size", 15 if _compact else 22)
	call_deferred("_layout_score_rows")

func _minimum_rows_height() -> float:
	var row_count := _row_records.size()
	var compact_header := 24.0 if _compact else 34.0
	var compact_row := 54.0 if _compact else 78.0
	var gap := 6.0 if _compact else 10.0
	return compact_header + gap * float(row_count + 1) + compact_row * float(row_count)

func _layout_score_rows() -> void:
	if not is_instance_valid(_rows_root) or _header_row == null:
		return
	var width := _rows_root.size.x
	var height := _rows_root.size.y
	if width <= 0.0 or height <= 0.0:
		return
	var header_height := 24.0 if _compact else 34.0
	var gap := 6.0 if _compact else 10.0
	var row_count := _row_records.size()
	_header_row.position = Vector2.ZERO
	_header_row.size = Vector2(width, header_height)
	if row_count == 0:
		return
	var available_row_height := (height - header_height - gap * float(row_count + 1)) / float(row_count)
	var row_height := clampf(available_row_height, 54.0 if _compact else 78.0, 64.0 if _compact else 94.0)
	var order := _final_order if _rows_moved else _start_order
	for index in order.size():
		var record := order[index]
		var row := record.row as PanelContainer
		if row == null:
			continue
		row.size = Vector2(width, row_height)
		if not _sequence_started or not _rows_moved:
			row.position = Vector2(0.0, header_height + gap + float(index) * (row_height + gap))

func _update_rows() -> void:
	if not _view_built or _rows_root == null or _sequence_started:
		return
	for child in _rows_root.get_children():
		if child != _header_row:
			child.free()
	_row_records.clear()
	_start_order.clear()
	_final_order.clear()
	_visible_rows.clear()
	if _recap == null or _recap.accumulated_after == null:
		return
	var source_index := 0
	for after_total in _recap.accumulated_after.totals:
		var recipient_id: String = after_total.recipient_id
		var previous_total = _score_total(_recap.accumulated_before, recipient_id)
		var round_total = _score_total(_recap.round_scores, recipient_id)
		var previous_points := 0 if previous_total == null else int(previous_total.points)
		var round_points := 0 if round_total == null else int(round_total.points)
		var display_name := str(_recipient_names.get(recipient_id, recipient_id))
		_start_order.append({
			"source_index": source_index,
			"recipient_id": recipient_id,
			"display_name": display_name,
			"previous_points": previous_points,
			"round_points": round_points,
			"total_points": int(after_total.points),
		})
		source_index += 1
	_start_order.sort_custom(Callable(self, "_sort_by_previous_score"))
	for index in _start_order.size():
		_start_order[index]["start_index"] = index
	_final_order = _start_order.duplicate()
	_final_order.sort_custom(Callable(self, "_sort_by_new_total"))
	for index in _final_order.size():
		_final_order[index]["target_index"] = index
		var record := _final_order[index]
		_visible_rows.append("%s | %d | +%d | %d" % [
			str(record.display_name),
			int(record.previous_points),
			int(record.round_points),
			int(record.total_points),
		])
	for record in _start_order:
		_build_score_row(record)
	_layout_panel()
	_layout_score_rows()

func _build_score_row(record: Dictionary) -> void:
	var row := PanelContainer.new()
	row.name = "Recipient_%s" % str(record.recipient_id)
	row.mouse_filter = Control.MOUSE_FILTER_IGNORE
	var is_leader := int(record.target_index) == 0
	var row_style := StyleBoxFlat.new()
	row_style.bg_color = Color("#FFF0F0") if is_leader else Color("#FFFFFF")
	row_style.border_color = BRAND_RED if is_leader else Color("#E2D4E5")
	row_style.set_border_width_all(2 if is_leader else 1)
	row_style.set_corner_radius_all(16)
	row_style.content_margin_left = 10.0
	row_style.content_margin_right = 10.0
	row_style.content_margin_top = 3.0
	row_style.content_margin_bottom = 3.0
	row.add_theme_stylebox_override("panel", row_style)
	_rows_root.add_child(row)

	var row_content := HBoxContainer.new()
	row_content.mouse_filter = Control.MOUSE_FILTER_IGNORE
	row_content.add_theme_constant_override("separation", 10)
	row.add_child(row_content)

	var participant_cell := HBoxContainer.new()
	participant_cell.name = "Participant"
	participant_cell.mouse_filter = Control.MOUSE_FILTER_IGNORE
	participant_cell.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	participant_cell.size_flags_stretch_ratio = _column_ratio(0)
	participant_cell.add_theme_constant_override("separation", 8)
	row_content.add_child(participant_cell)
	var avatar_row := HBoxContainer.new()
	avatar_row.name = "Avatars"
	avatar_row.mouse_filter = Control.MOUSE_FILTER_IGNORE
	avatar_row.add_theme_constant_override("separation", -5)
	participant_cell.add_child(avatar_row)
	var member_ids := _member_ids_for_recipient(str(record.recipient_id))
	if member_ids.is_empty():
		member_ids.append(str(record.recipient_id))
	for member_id in member_ids:
		var resolved := _resolve_member_texture(member_id)
		var avatar := TextureRect.new()
		avatar.name = "Avatar_%s" % member_id
		avatar.texture = resolved.get("texture") as Texture2D
		avatar.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
		avatar.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_CENTERED
		avatar.custom_minimum_size = Vector2(25.0, 36.0)
		avatar.mouse_filter = Control.MOUSE_FILTER_IGNORE
		if bool(resolved.get("chroma", false)):
			var material := ShaderMaterial.new()
			material.shader = CHROMA_KEY_SHADER
			avatar.material = material
		avatar_row.add_child(avatar)

	var names := VBoxContainer.new()
	names.name = "Names"
	names.mouse_filter = Control.MOUSE_FILTER_IGNORE
	names.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	names.size_flags_vertical = Control.SIZE_EXPAND_FILL
	names.alignment = BoxContainer.ALIGNMENT_CENTER
	names.add_theme_constant_override("separation", 0)
	participant_cell.add_child(names)
	var name_label := _make_name_label(str(record.display_name), 20, BRAND_PLUM)
	name_label.name = "DisplayName"
	names.add_child(name_label)
	var members_label := _make_name_label(_member_display_names(member_ids), 13, Color("#765E7B"))
	members_label.name = "Members"
	members_label.visible = not members_label.text.is_empty() and members_label.text != str(record.display_name)
	names.add_child(members_label)

	var previous_label := _make_label(str(record.previous_points), 22, Color("#6F5474"))
	previous_label.name = "PreviousScore"
	_configure_column(previous_label, _column_ratio(1))
	row_content.add_child(previous_label)
	var round_label := _make_label("+0", 22, Color("#2D8A51"), true)
	round_label.name = "RoundScore"
	_configure_column(round_label, _column_ratio(2))
	row_content.add_child(round_label)
	var total_label := _make_label(str(record.previous_points), 22, BRAND_RED, true)
	total_label.name = "AccumulatedScore"
	_configure_column(total_label, _column_ratio(3))
	row_content.add_child(total_label)

	record["row"] = row
	record["participant_cell"] = participant_cell
	record["avatar_row"] = avatar_row
	record["name_label"] = name_label
	record["members_label"] = members_label
	record["previous_label"] = previous_label
	record["round_score_label"] = round_label
	record["total_label"] = total_label
	_row_records.append(record)

func _start_recap_sequence() -> void:
	if _sequence_started or not is_inside_tree():
		return
	_sequence_started = true
	if _recap == null or _row_records.is_empty():
		sequence_completed.emit()
		return
	await get_tree().process_frame
	if not is_inside_tree():
		return
	_layout_score_rows()
	_rows_moved = true
	var score_tween := create_tween()
	score_tween.set_parallel(true)
	score_tween.set_trans(Tween.TRANS_CUBIC)
	score_tween.set_ease(Tween.EASE_IN_OUT)
	for record in _row_records:
		var round_label := record.round_score_label as Label
		var total_label := record.total_label as Label
		if round_label != null:
			round_label.text = "+0"
		if total_label != null:
			total_label.text = str(record.previous_points)
		score_tween.tween_method(
			Callable(self, "_set_animated_score").bind(record, false),
			0.0,
			float(record.round_points),
			SCORE_COUNT_DURATION
		)
		score_tween.tween_method(
			Callable(self, "_set_animated_score").bind(record, true),
			float(record.previous_points),
			float(record.total_points),
			SCORE_COUNT_DURATION
		)
		var row := record.row as PanelContainer
		if row != null:
			row.size.x = _rows_root.size.x
	await _animate_rows_to_final_order()
	if score_tween.is_running():
		await score_tween.finished
	if not is_inside_tree():
		return
	for record in _row_records:
		var row := record.row as PanelContainer
		if row != null:
			row.position = _row_position(int(record.target_index))
			row.modulate = Color.WHITE
			row.z_index = 0
	await get_tree().create_timer(RESULT_HOLD_DURATION).timeout
	if is_inside_tree():
		sequence_completed.emit()

func _animate_rows_to_final_order() -> void:
	var current_order: Array[Dictionary] = []
	for record in _start_order:
		current_order.append(record)
	var exit_x := _rows_root.size.x + 12.0
	for target_index in _final_order.size():
		var wanted := _final_order[target_index]
		var current_index := target_index
		while current_index < current_order.size() and str(current_order[current_index].recipient_id) != str(wanted.recipient_id):
			current_index += 1
		if current_index >= current_order.size() or current_index == target_index:
			continue
		var moving_record := current_order[current_index]
		var moving_row := moving_record.row as PanelContainer
		if moving_row == null:
			continue
		await _tween_row_position(moving_row, Vector2(exit_x, moving_row.position.y), ROW_EXIT_DURATION)
		for shift_index in range(current_index - 1, target_index - 1, -1):
			var shifted_record := current_order[shift_index]
			var shifted_row := shifted_record.row as PanelContainer
			if shifted_row == null:
				continue
			await _tween_row_position(shifted_row, _row_position(shift_index + 1), ROW_SHIFT_DURATION)
			current_order[shift_index + 1] = shifted_record
		await _tween_row_position(moving_row, _row_position(target_index), ROW_ENTER_DURATION)
		current_order[target_index] = moving_record

func _tween_row_position(row: Control, target_position: Vector2, duration: float) -> void:
	var tween := create_tween()
	tween.set_trans(Tween.TRANS_CUBIC)
	tween.set_ease(Tween.EASE_IN_OUT)
	tween.tween_property(row, "position", target_position, duration)
	await tween.finished

func _set_animated_score(value: float, record: Dictionary, is_total: bool) -> void:
	if not is_instance_valid(self):
		return
	var label := (record.total_label if is_total else record.round_score_label) as Label
	if label == null:
		return
	var points := roundi(value)
	label.text = str(points) if is_total else "+%d" % points

func _row_position(index: int) -> Vector2:
	var header_height := 24.0 if _compact else 34.0
	var gap := 6.0 if _compact else 10.0
	var row_height := 54.0 if _compact else 78.0
	if not _row_records.is_empty():
		var row := _row_records[0].row as Control
		if row != null and row.size.y > 0.0:
			row_height = row.size.y
	return Vector2(0.0, header_height + gap + float(index) * (row_height + gap))

func _sort_by_previous_score(a: Dictionary, b: Dictionary) -> bool:
	if int(a.previous_points) == int(b.previous_points):
		return int(a.source_index) < int(b.source_index)
	return int(a.previous_points) > int(b.previous_points)

func _sort_by_new_total(a: Dictionary, b: Dictionary) -> bool:
	if int(a.total_points) == int(b.total_points):
		return int(a.start_index) < int(b.start_index)
	return int(a.total_points) > int(b.total_points)

func _column_ratio(index: int) -> float:
	return [2.3, 0.72, 0.85, 0.9][clampi(index, 0, 3)]

func _configure_column(control: Control, ratio: float) -> void:
	control.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	control.size_flags_stretch_ratio = ratio

func _heading_text(index: int) -> String:
	if not _compact:
		return ["Jugador", "Anterior", "Esta ronda", "Acumulado"][index]
	return ["Jugador", "Antes", "Ronda", "Total"][index]

func _member_ids_for_recipient(recipient_id: String) -> Array[String]:
	var members: Array[String] = []
	if _host == null or not _host.has_method("get_active_player_ids"):
		return members
	for player_id in _host.call("get_active_player_ids"):
		var score_recipient := str(_host.call("get_score_recipient_id", player_id)) if _host.has_method("get_score_recipient_id") else str(player_id)
		if score_recipient == recipient_id:
			members.append(str(player_id))
	return members

func _member_display_names(member_ids: Array[String]) -> String:
	var names: Array[String] = []
	for member_id in member_ids:
		var display_name := str(_host.call("get_player_display_name", member_id)) if _host != null and _host.has_method("get_player_display_name") else member_id
		if not display_name.is_empty():
			names.append(display_name)
	return " · ".join(names)

func _resolve_member_texture(player_id: String) -> Dictionary:
	if _host != null and _host.has_method("get_player_custom_character_texture"):
		var custom_texture: Texture2D = _host.call("get_player_custom_character_texture", player_id)
		if custom_texture != null:
			return {"texture": custom_texture, "chroma": false}
	if _host != null and _host.has_method("get_player_character_texture"):
		var shared_texture: Texture2D = _host.call("get_player_character_texture", player_id)
		if shared_texture != null:
			return {"texture": shared_texture, "chroma": false}
	var player_ids: Array = _host.call("get_active_player_ids") if _host != null and _host.has_method("get_active_player_ids") else []
	var fallback_id := "P%d" % (player_ids.find(player_id) + 1)
	return {"texture": DEFAULT_PLAYER_TEXTURES.get(fallback_id) as Texture2D, "chroma": true}

func _score_total(scoreboard, recipient_id: String):
	if scoreboard == null:
		return null
	return scoreboard.get_total(recipient_id)

func _make_label(value: String, font_size: int, color: Color, bold := false) -> Label:
	var label := Label.new()
	label.text = value
	label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	label.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	label.add_theme_font_size_override("font_size", font_size)
	label.add_theme_color_override("font_color", color)
	label.mouse_filter = Control.MOUSE_FILTER_IGNORE
	if bold:
		label.add_theme_color_override("font_shadow_color", Color(0.0, 0.0, 0.0, 0.35))
		label.add_theme_constant_override("shadow_offset_x", 1)
		label.add_theme_constant_override("shadow_offset_y", 1)
	return label

func _make_name_label(value: String, font_size: int, color: Color) -> Label:
	var label := _make_label(value, font_size, color)
	label.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	label.text_overrun_behavior = TextServer.OVERRUN_TRIM_ELLIPSIS
	label.clip_text = true
	return label

func _on_viewport_size_changed() -> void:
	if not is_inside_tree():
		return
	set_anchors_preset(Control.PRESET_TOP_LEFT)
	queue_redraw()
	refresh_layout(get_viewport_rect().size)

func _format_round_label() -> String:
	var round_text := "RONDA %d / %d" % [_round_number, _total_rounds]
	return "%s  ·  %s" % [_game_display_name.to_upper(), round_text] if not _game_display_name.is_empty() else "RESUMEN DE %s" % round_text
