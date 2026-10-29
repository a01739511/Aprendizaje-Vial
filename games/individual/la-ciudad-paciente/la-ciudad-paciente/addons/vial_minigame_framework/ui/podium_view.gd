extends Control
class_name PodiumView

const PodiumResultType = preload("res://addons/vial_minigame_framework/core/models/podium_result.gd")
const FRAME_TEXTURE = preload("res://addons/vial_minigame_framework/ui/assets/podium/android/podium_frame.svg")
const RANK_TEXTURES: Array[Texture2D] = [
	preload("res://addons/vial_minigame_framework/ui/assets/podium/android/podium_base_1.svg"),
	preload("res://addons/vial_minigame_framework/ui/assets/podium/android/podium_base_2.svg"),
	preload("res://addons/vial_minigame_framework/ui/assets/podium/android/podium_base_3.svg"),
	preload("res://addons/vial_minigame_framework/ui/assets/podium/android/podium_base_4.svg"),
]
const TEAM_RANK_TEXTURES: Array[Texture2D] = [
	preload("res://addons/vial_minigame_framework/ui/assets/podium/android/team_base_1.svg"),
	preload("res://addons/vial_minigame_framework/ui/assets/podium/android/team_base_2.svg"),
]
const PATTERN_TEXTURES: Array[Texture2D] = [
	preload("res://addons/vial_minigame_framework/ui/assets/podium/android/pattern/podium_pattern_desafio.png"),
	preload("res://addons/vial_minigame_framework/ui/assets/podium/android/pattern/podium_pattern_enfoque.png"),
	preload("res://addons/vial_minigame_framework/ui/assets/podium/android/pattern/podium_pattern_accion.png"),
	preload("res://addons/vial_minigame_framework/ui/assets/podium/android/pattern/podium_pattern_resultados.png"),
]
const DEFAULT_PLAYER_TEXTURES := {
	"P1": preload("res://addons/vial_minigame_framework/ui/assets/podium/android/podium_character_j1.svg"),
	"P2": preload("res://addons/vial_minigame_framework/ui/assets/podium/android/podium_character_j2.svg"),
	"P3": preload("res://addons/vial_minigame_framework/ui/assets/podium/android/podium_character_j3.svg"),
	"P4": preload("res://addons/vial_minigame_framework/ui/assets/podium/android/podium_character_j4.svg"),
}

const BACKGROUND_COLOR := Color("#100d1d")
const PATTERN_TILE_COLOR := Color("#621A66")
const PATTERN_TILE_OPACITY := 0.13
const PATTERN_PURPLE_TINT := Color("#9B5AA1")
const PATTERN_RED_TINT := Color("#F05254")
# Matches the final Android podium build's MobilityBackground icon opacity.
const PATTERN_OPACITY := 0.3888
const TEXT_COLOR := Color("#FFF8F2")
const LABEL_TEXT_COLOR := Color("#FFFFFF")
const LABEL_DARK_COLOR := Color("#342345")
const FRAME_ASPECT_RATIO := 1243.0 / 627.0
const PODIUM_OVERLAP_RATIO := 0.72
const TEAM_PODIUM_OVERLAP_RATIO := 0.45
const CHARACTER_RISE_DURATION := 0.60
const CHARACTER_SETTLE_DURATION := 0.18
const PLATFORM_REVEAL_DURATION := 0.80
const FRAME_REVEAL_DURATION := 0.52
const BETWEEN_CHARACTERS_DELAY := 0.06
const SCORE_BLOCK_HEIGHT := 40.0

var _backdrop: ColorRect
var _stages_root: Control
var _podium: PodiumResultType
var _host: Node
var _visible_entry_texts: Array[String] = []
var _stage_records: Array[Dictionary] = []
var _pattern_textures: Array[Texture2D] = []
var _pattern_tile_style: StyleBoxFlat
var _has_revealed := false
var _compact := false

func _ready() -> void:
	mouse_filter = Control.MOUSE_FILTER_STOP
	z_index = 5
	_backdrop = get_node_or_null("Backdrop") as ColorRect
	_stages_root = get_node_or_null("Stages") as Control
	if _backdrop != null:
		_backdrop.visible = false
		_backdrop.mouse_filter = Control.MOUSE_FILTER_IGNORE
	if _stages_root != null:
		_stages_root.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_pattern_textures = _build_pattern_textures()
	_pattern_tile_style = StyleBoxFlat.new()
	_pattern_tile_style.bg_color = Color(PATTERN_TILE_COLOR, PATTERN_TILE_OPACITY)
	_pattern_tile_style.set_corner_radius_all(11)
	_build_structure()
	var viewport := get_viewport()
	if viewport != null and not viewport.size_changed.is_connected(_on_viewport_size_changed):
		viewport.size_changed.connect(_on_viewport_size_changed)
	_on_viewport_size_changed()
	_render_podium()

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
			var background_rect := Rect2(left + tile_size * 0.12, top + tile_size * 0.12, tile_size * 0.70, tile_size * 0.70)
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

## Renders a defensive copy of the Host's final ranking.
func render(podium: PodiumResultType) -> void:
	_podium = podium.duplicate_snapshot() if podium != null else null
	if is_inside_tree():
		_render_podium()

func bind_to_host(host: Node) -> void:
	_host = host

func refresh_layout(viewport_size: Vector2) -> void:
	if not is_inside_tree():
		return
	position = Vector2.ZERO
	size = viewport_size
	queue_redraw()
	_layout_content(viewport_size)

func get_title_text() -> String:
	return "Podio final"

func get_visible_entry_texts() -> Array[String]:
	return _visible_entry_texts.duplicate()

func get_podium() -> PodiumResultType:
	if _podium == null:
		return null
	return _podium.duplicate_snapshot()

## Lets the higher-z shared home control receive pointer and touch input.
func _has_point(point: Vector2) -> bool:
	if _host != null:
		var view_global_rect := get_global_rect()
		for getter_name in ["get_home_hold_control", "get_audio_toggle_control"]:
			if not _host.has_method(getter_name):
				continue
			var action_control := _host.call(getter_name) as Control
			if not is_instance_valid(action_control) or not action_control.visible or not action_control.is_inside_tree():
				continue
			var action_global_rect := action_control.get_global_rect()
			var action_rect := Rect2(action_global_rect.position - view_global_rect.position, action_global_rect.size)
			if action_rect.has_point(point):
				return false
	return true

func _build_structure() -> void:
	if _stages_root == null:
		return
	for child in _stages_root.get_children():
		child.free()
	var entries_layer := Control.new()
	entries_layer.name = "PodiumEntries"
	entries_layer.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_stages_root.add_child(entries_layer)
	_stages_root.set_meta("entries_layer", entries_layer)

func _render_podium() -> void:
	var entries_layer := _get_entries_layer()
	if entries_layer == null:
		return
	for child in entries_layer.get_children():
		child.free()
	_stage_records.clear()
	_visible_entry_texts.clear()
	_has_revealed = false
	if _podium == null or _podium.entries.is_empty():
		queue_redraw()
		return

	for entry in _podium.entries:
		_visible_entry_texts.append(_format_entry(entry))
	for index in _get_visual_order():
		var record := _create_stage(_podium.entries[index], index)
		_stage_records.append(record)
		entries_layer.add_child(record.stage)

	_layout_content(get_viewport_rect().size)
	_start_reveal_animation()
	queue_redraw()

func _create_stage(entry, source_index: int) -> Dictionary:
	var stage := Control.new()
	stage.name = "Place_%d_%d" % [int(entry.rank), source_index + 1]
	stage.mouse_filter = Control.MOUSE_FILTER_IGNORE
	stage.clip_contents = false

	var frame_clip := Control.new()
	frame_clip.name = "FrameClip"
	frame_clip.mouse_filter = Control.MOUSE_FILTER_IGNORE
	frame_clip.clip_contents = true
	stage.add_child(frame_clip)

	var frame_group := Control.new()
	frame_group.name = "FrameAndName"
	frame_group.mouse_filter = Control.MOUSE_FILTER_IGNORE
	frame_group.clip_contents = false
	frame_clip.add_child(frame_group)

	var team_frame_parts: Dictionary = {}
	if bool(entry.is_team):
		team_frame_parts = _create_team_frame(frame_group)
	else:
		var frame := TextureRect.new()
		frame.name = "PlayerFrame"
		frame.texture = FRAME_TEXTURE
		frame.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
		frame.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_CENTERED
		frame.texture_filter = CanvasItem.TEXTURE_FILTER_LINEAR
		frame.mouse_filter = Control.MOUSE_FILTER_IGNORE
		frame_group.add_child(frame)
		team_frame_parts["individual_frame"] = frame

	var name_label := _make_label(str(entry.display_name), 16, LABEL_TEXT_COLOR, true)
	name_label.name = "ParticipantName"
	name_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	name_label.text_overrun_behavior = TextServer.OVERRUN_TRIM_ELLIPSIS
	name_label.z_index = 3
	frame_group.add_child(name_label)

	var base := TextureRect.new()
	base.name = "PodiumPlatform"
	base.texture = _rank_texture(int(entry.rank), bool(entry.is_team))
	base.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	base.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_CENTERED
	base.texture_filter = CanvasItem.TEXTURE_FILTER_LINEAR
	base.mouse_filter = Control.MOUSE_FILTER_IGNORE
	base.modulate.a = 0.0
	base.z_index = 2
	stage.add_child(base)

	var actors_clip := Control.new()
	actors_clip.name = "RisingCharactersClip"
	actors_clip.mouse_filter = Control.MOUSE_FILTER_IGNORE
	actors_clip.clip_contents = true
	actors_clip.z_index = 1
	stage.add_child(actors_clip)

	var actors_behind := Control.new()
	actors_behind.name = "CharactersBehindPlatform"
	actors_behind.mouse_filter = Control.MOUSE_FILTER_IGNORE
	actors_behind.visible = false
	actors_clip.add_child(actors_behind)

	var actors_front := Control.new()
	actors_front.name = "CharactersInFrontOfPlatform"
	actors_front.mouse_filter = Control.MOUSE_FILTER_IGNORE
	actors_front.z_index = 3
	actors_front.visible = false
	stage.add_child(actors_front)

	var actor_nodes: Array[TextureRect] = []
	var member_ids: Array = entry.member_ids
	if member_ids.is_empty():
		member_ids = [str(entry.recipient_id)]
	var visible_member_count := mini(member_ids.size(), 2 if bool(entry.is_team) else 1)
	for member_index in range(visible_member_count):
		var member_id := str(member_ids[member_index])
		var texture := _get_player_texture(member_id)
		var behind_actor := _make_character(member_id, texture)
		var front_actor := _make_character(member_id + "Front", texture)
		front_actor.visible = false
		actors_behind.add_child(behind_actor)
		actors_front.add_child(front_actor)
		actor_nodes.append(behind_actor)

	var score_label := _make_label("%d.º · %d pts" % [int(entry.rank), int(entry.points)], 14, TEXT_COLOR, true)
	score_label.name = "PlaceAndPoints"
	score_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	score_label.modulate.a = 0.0
	stage.add_child(score_label)

	var members_label := _make_label(" · ".join(entry.member_names), 11, Color("#F3EAF4"), false)
	members_label.name = "TeamMembers"
	members_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	members_label.text_overrun_behavior = TextServer.OVERRUN_TRIM_ELLIPSIS
	members_label.clip_text = true
	members_label.visible = bool(entry.is_team) and not entry.member_names.is_empty()
	members_label.modulate.a = 0.0
	stage.add_child(members_label)

	return {
		"entry": entry,
		"source_index": source_index,
		"stage": stage,
		"frame_clip": frame_clip,
		"frame_group": frame_group,
		"team_frame_parts": team_frame_parts,
		"name_label": name_label,
		"base": base,
		"actors_clip": actors_clip,
		"actors_behind": actors_behind,
		"actors_front": actors_front,
		"actor_nodes": actor_nodes,
		"score_label": score_label,
		"members_label": members_label,
	}

func _make_character(node_name: String, texture: Texture2D) -> TextureRect:
	var actor := TextureRect.new()
	actor.name = "Character_%s" % node_name
	actor.texture = texture
	actor.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	actor.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_CENTERED
	actor.texture_filter = CanvasItem.TEXTURE_FILTER_LINEAR
	actor.mouse_filter = Control.MOUSE_FILTER_IGNORE
	return actor

func _create_team_frame(parent: Control) -> Dictionary:
	var outer := _make_rounded_panel(Color("#040805"))
	var purple := _make_rounded_panel(Color("#784291"))
	var cream := _make_rounded_panel(Color("#FBF5EF"))
	var pill := _make_rounded_panel(LABEL_DARK_COLOR)
	parent.add_child(outer)
	parent.add_child(purple)
	parent.add_child(cream)
	parent.add_child(pill)
	return {"outer": outer, "purple": purple, "cream": cream, "pill": pill}

func _make_rounded_panel(color: Color) -> Panel:
	var panel := Panel.new()
	panel.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_apply_panel_style(panel, color, 14.0)
	return panel

func _apply_panel_style(panel: Panel, color: Color, radius: float) -> void:
	var style := StyleBoxFlat.new()
	style.bg_color = color
	style.corner_radius_top_left = roundi(radius)
	style.corner_radius_top_right = roundi(radius)
	style.corner_radius_bottom_left = roundi(radius)
	style.corner_radius_bottom_right = roundi(radius)
	panel.add_theme_stylebox_override("panel", style)

func _layout_content(viewport_size: Vector2) -> void:
	if _stages_root == null or viewport_size.x <= 0.0 or viewport_size.y <= 0.0:
		return
	_stages_root.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	_compact = viewport_size.y < 500.0 or viewport_size.x < 760.0
	var entry_count := _stage_records.size()
	if entry_count == 0:
		return

	var side_padding := maxf(12.0, viewport_size.x * 0.025)
	var gap := clampf(viewport_size.x * 0.012, 8.0, 20.0)
	var total_base_width_units := 0.0
	var maximum_slot_height_units := 0.0
	var has_teams := false
	for record in _stage_records:
		var entry = record.entry
		var base_texture := _rank_texture(int(entry.rank), bool(entry.is_team))
		var base_source_size := base_texture.get_size()
		var base_width_units := maxf(base_source_size.x, 1.0)
		var base_height_units := maxf(base_source_size.y, 1.0)
		var frame_ratio := _frame_aspect_ratio(bool(entry.is_team))
		var frame_height_units := base_width_units * frame_ratio * _frame_height_scale(int(entry.rank))
		var overlap_ratio := TEAM_PODIUM_OVERLAP_RATIO if bool(entry.is_team) else PODIUM_OVERLAP_RATIO
		var slot_height_units := frame_height_units + base_height_units * (1.0 - overlap_ratio)
		total_base_width_units += base_width_units
		maximum_slot_height_units = maxf(maximum_slot_height_units, slot_height_units)
		has_teams = has_teams or bool(entry.is_team)

	var total_gap := gap * float(maxi(entry_count - 1, 0))
	var available_width := maxf(viewport_size.x - side_padding * 2.0 - total_gap, 1.0)
	var width_scale := minf(1.0, available_width / maxf(total_base_width_units, 1.0))
	var label_reserve := SCORE_BLOCK_HEIGHT if has_teams else 27.0
	var available_height := maxf(viewport_size.y - 20.0 - 14.0 - 88.0 - label_reserve, 1.0)
	var height_scale := minf(1.0, available_height / maxf(maximum_slot_height_units, 1.0))
	var content_scale := 0.68 if has_teams and _compact else (0.702 if has_teams else 0.75)
	var scale_factor := maxf(minf(width_scale, height_scale) * content_scale, 0.16)
	var scaled_total_width := 0.0
	for record in _stage_records:
		var entry = record.entry
		scaled_total_width += _rank_texture(int(entry.rank), bool(entry.is_team)).get_size().x * scale_factor
	scaled_total_width += total_gap
	var group_left := maxf((viewport_size.x - scaled_total_width) * 0.5, side_padding)
	var base_bottom := viewport_size.y - 14.0 - 88.0 - label_reserve
	var cursor_x := group_left

	for record in _stage_records:
		var entry = record.entry
		var stage := record.stage as Control
		var base := record.base as TextureRect
		var frame_clip := record.frame_clip as Control
		var frame_group := record.frame_group as Control
		var actors_clip := record.actors_clip as Control
		var actors_behind := record.actors_behind as Control
		var actors_front := record.actors_front as Control
		var base_source_size := base.texture.get_size() if base.texture != null else Vector2(1.0, 1.0)
		var base_size := base_source_size * scale_factor
		var frame_height := base_size.x * _frame_aspect_ratio(bool(entry.is_team)) * _frame_height_scale(int(entry.rank))
		var overlap_ratio := TEAM_PODIUM_OVERLAP_RATIO if bool(entry.is_team) else PODIUM_OVERLAP_RATIO
		var overlap := base_size.y * overlap_ratio
		var frame_top := base_bottom - (frame_height + base_size.y - overlap)
		var base_top := base_bottom - base_size.y
		var slot_width := base_size.x

		stage.position = Vector2(cursor_x, 0.0)
		stage.size = Vector2(slot_width, viewport_size.y)
		var local_base_left := 0.0
		base.position = Vector2(local_base_left, base_top)
		base.size = base_size
		frame_clip.position = Vector2(local_base_left, frame_top)
		frame_clip.size = Vector2(base_size.x, frame_height)
		frame_group.position = Vector2(0.0, frame_height)
		frame_group.size = Vector2(base_size.x, frame_height)
		_layout_frame_art(record, base_size, frame_height, int(entry.rank), bool(entry.is_team))

		var is_team := bool(entry.is_team)
		var label_height := frame_height * (0.11 if is_team else 0.075)
		var label_top := frame_height * (0.05 if is_team else 0.075)
		var label_width := base_size.x * (0.62 if is_team else 0.72)
		var name_label := record.name_label as Label
		name_label.position = Vector2((base_size.x - label_width) * 0.5, label_top)
		name_label.size = Vector2(label_width, label_height)
		var font_size := int(clampf(label_height * 0.34, 9.0, 15.0))
		var label_font := name_label.get_theme_default_font()
		if label_font != null:
			while font_size > 9 and label_font.get_string_size(
				name_label.text,
				HORIZONTAL_ALIGNMENT_LEFT,
				-1.0,
				font_size
			).x > label_width - 8.0:
				font_size -= 1
		name_label.add_theme_font_size_override("font_size", font_size)

		var clip_height := maxf(frame_height - overlap, 0.0)
		actors_clip.position = Vector2(local_base_left, frame_top)
		actors_clip.size = Vector2(base_size.x, clip_height)
		var character_base_offset := _character_base_offset(int(entry.rank), bool(entry.is_team), base_size.y)
		_layout_characters(record, base_size, frame_height, base_top, frame_top, character_base_offset, clip_height)

		var score_label := record.score_label as Label
		score_label.position = Vector2(0.0, base_bottom + 4.0)
		score_label.size = Vector2(slot_width, 20.0)
		score_label.add_theme_font_size_override("font_size", 11 if _compact else 14)
		var members_label := record.members_label as Label
		members_label.position = Vector2(2.0, base_bottom + 21.0)
		members_label.size = Vector2(slot_width - 4.0, 16.0)
		members_label.add_theme_font_size_override("font_size", 9 if _compact else 11)
		cursor_x += slot_width + gap

func _layout_frame_art(record: Dictionary, base_size: Vector2, frame_height: float, rank: int, is_team: bool) -> void:
	var parts: Dictionary = record.team_frame_parts
	if not is_team:
		var frame := parts.get("individual_frame") as TextureRect
		if frame != null:
			frame.position = Vector2.ZERO
			frame.size = Vector2(base_size.x, frame_height)
		return

	var outer := parts.get("outer") as Panel
	var purple := parts.get("purple") as Panel
	var cream := parts.get("cream") as Panel
	var pill := parts.get("pill") as Panel
	var border := 5.0
	var inner_border := 8.0
	var radius := base_size.x * 0.075
	outer.position = Vector2.ZERO
	outer.size = Vector2(base_size.x, frame_height)
	purple.position = Vector2.ONE * border
	purple.size = Vector2(base_size.x - border * 2.0, frame_height - border * 2.0)
	cream.position = Vector2.ONE * inner_border
	cream.size = Vector2(base_size.x - inner_border * 2.0, frame_height - inner_border * 2.0)
	var pill_size := Vector2(base_size.x * 0.62, frame_height * 0.11)
	pill.position = Vector2((base_size.x - pill_size.x) * 0.5, frame_height * 0.05)
	pill.size = pill_size
	_apply_panel_style(outer, Color("#040805"), radius)
	_apply_panel_style(purple, Color("#784291"), maxf(radius - border, 2.0))
	_apply_panel_style(cream, Color("#FBF5EF"), maxf(radius - inner_border, 2.0))
	_apply_panel_style(pill, LABEL_DARK_COLOR, pill_size.y * 0.5)

func _layout_characters(
	record: Dictionary,
	base_size: Vector2,
	frame_height: float,
	base_top: float,
	frame_top: float,
	base_offset: float,
	clip_height: float
) -> void:
	var entry = record.entry
	var actors_behind := record.actors_behind as Control
	var actors_front := record.actors_front as Control
	var actor_nodes: Array[TextureRect] = record.actor_nodes
	var member_ids: Array = entry.member_ids
	if member_ids.is_empty():
		member_ids = [str(entry.recipient_id)]
	var member_count := actor_nodes.size()
	var character_height_ratio := 0.50
	if bool(entry.is_team):
		character_height_ratio = 0.60 if member_count > 1 else 0.62
	var character_height := frame_height * character_height_ratio
	var actor_spacing := minf(10.0, base_size.x * 0.04)
	var widths: Array[float] = []
	var total_actor_width := 0.0
	for actor_index in member_count:
		var actor := actor_nodes[actor_index]
		var texture_size := actor.texture.get_size() if actor.texture != null else Vector2(0.76, 1.0)
		var aspect := texture_size.x / maxf(texture_size.y, 1.0)
		var max_fraction := 0.43 if member_count > 1 else 0.88
		var actor_width := minf(character_height * aspect, base_size.x * max_fraction)
		widths.append(actor_width)
		total_actor_width += actor_width
	total_actor_width += actor_spacing * float(maxi(member_count - 1, 0))
	var actor_left := (base_size.x - total_actor_width) * 0.5
	var final_actor_top := base_top + base_offset - character_height
	var local_final_y := final_actor_top - frame_top
	var start_y := local_final_y + character_height * 1.04
	var overshoot_y := local_final_y - character_height * 0.05
	actors_behind.position = Vector2(0.0, start_y)
	actors_behind.size = Vector2(base_size.x, character_height)
	actors_front.position = Vector2(0.0, base_top + base_offset - character_height)
	actors_front.size = Vector2(base_size.x, character_height)
	var cursor_actor_x := actor_left
	for actor_index in member_count:
		var actor_width := widths[actor_index]
		var behind := actors_behind.get_child(actor_index) as TextureRect
		var front := actors_front.get_child(actor_index) as TextureRect
		behind.position = Vector2(cursor_actor_x, 0.0)
		behind.size = Vector2(actor_width, character_height)
		front.position = Vector2(cursor_actor_x, 0.0)
		front.size = Vector2(actor_width, character_height)
		cursor_actor_x += actor_width + actor_spacing
	actors_behind.set_meta("start_y", start_y)
	actors_behind.set_meta("overshoot_y", overshoot_y)
	actors_behind.set_meta("final_y", local_final_y)
	actors_front.position.y = base_top + base_offset - character_height
	_actors_clip_size_guard(record, base_size, clip_height)

func _actors_clip_size_guard(record: Dictionary, base_size: Vector2, clip_height: float) -> void:
	var actors_clip := record.actors_clip as Control
	if actors_clip != null:
		actors_clip.size = Vector2(base_size.x, clip_height)

func _start_reveal_animation() -> void:
	if _has_revealed or not is_inside_tree():
		return
	_has_revealed = true
	call_deferred("_animate_android_podium_reveal")

func _animate_android_podium_reveal() -> void:
	if not is_inside_tree() or _stage_records.is_empty():
		return
	await get_tree().create_timer(0.12).timeout
	var platform_tween := create_tween()
	platform_tween.set_parallel(true)
	for record in _stage_records:
		var base := record.base as TextureRect
		var score := record.score_label as Label
		var members := record.members_label as Label
		platform_tween.tween_property(base, "modulate:a", 1.0, PLATFORM_REVEAL_DURATION)
		platform_tween.tween_property(score, "modulate:a", 1.0, PLATFORM_REVEAL_DURATION)
		if members.visible:
			platform_tween.tween_property(members, "modulate:a", 1.0, PLATFORM_REVEAL_DURATION)
	platform_tween.set_trans(Tween.TRANS_LINEAR)
	await platform_tween.finished
	await get_tree().create_timer(0.12).timeout
	var frame_tween := create_tween()
	frame_tween.set_parallel(true)
	for record in _stage_records:
		var frame_group := record.frame_group as Control
		frame_tween.tween_property(frame_group, "position:y", 0.0, FRAME_REVEAL_DURATION)
	frame_tween.set_trans(Tween.TRANS_CUBIC).set_ease(Tween.EASE_OUT)
	await frame_tween.finished
	await get_tree().create_timer(0.09).timeout

	var highest_rank := 1
	for record in _stage_records:
		highest_rank = maxi(highest_rank, int(record.entry.rank))
	for rank in range(highest_rank, 0, -1):
		for record in _stage_records:
			if int(record.entry.rank) != rank:
				continue
			var behind := record.actors_behind as Control
			var front_layer := record.actors_front as Control
			var start_y := float(behind.get_meta("start_y", 0.0))
			var overshoot_y := float(behind.get_meta("overshoot_y", 0.0))
			var final_y := float(behind.get_meta("final_y", 0.0))
			var frame_clip := record.frame_clip as Control
			_begin_character_rise(record, start_y)
			await _animate_layer_fast_out_slow_in(behind, start_y, overshoot_y, CHARACTER_RISE_DURATION)
			_finish_character_rise(record, overshoot_y)
			var front_start_y := frame_clip.position.y + overshoot_y
			var front_final_y := frame_clip.position.y + final_y
			await _animate_layer_fast_out_slow_in(front_layer, front_start_y, front_final_y, CHARACTER_SETTLE_DURATION)
			_ensure_character_rise_settled(record, front_final_y)
			await get_tree().create_timer(BETWEEN_CHARACTERS_DELAY).timeout

func _begin_character_rise(record: Dictionary, start_y: float) -> void:
	var behind := record.actors_behind as Control
	if not is_instance_valid(behind):
		return
	behind.position.y = start_y
	behind.visible = true

func _finish_character_rise(record: Dictionary, overshoot_y: float) -> void:
	var behind := record.actors_behind as Control
	var front := record.actors_front as Control
	var front_layer := record.actors_front as Control
	if not is_instance_valid(behind) or not is_instance_valid(front):
		return
	front_layer.position.y = (record.frame_clip as Control).position.y + overshoot_y
	front_layer.visible = true
	for child in front.get_children():
		var actor := child as CanvasItem
		if actor != null:
			actor.visible = true
	behind.visible = false

func _ensure_character_rise_settled(record: Dictionary, final_y: float) -> void:
	var behind := record.actors_behind as Control
	var front_layer := record.actors_front as Control
	if not is_instance_valid(behind) or not is_instance_valid(front_layer):
		return
	front_layer.position.y = final_y
	front_layer.visible = true
	for child in front_layer.get_children():
		var actor := child as CanvasItem
		if actor != null:
			actor.visible = true
	behind.visible = false

func _animate_layer_fast_out_slow_in(layer: Control, start_y: float, end_y: float, duration: float) -> void:
	if not is_instance_valid(layer):
		return
	if duration <= 0.0:
		layer.position.y = end_y
		return
	var elapsed := 0.0
	layer.position.y = start_y
	while elapsed < duration:
		await get_tree().process_frame
		if not is_instance_valid(layer):
			return
		elapsed = minf(elapsed + get_process_delta_time(), duration)
		layer.position.y = lerpf(start_y, end_y, _fast_out_slow_in_easing(elapsed / duration))
	layer.position.y = end_y

## Matches Android's FastOutSlowInEasing cubic Bezier (0.4, 0, 0.2, 1).
func _fast_out_slow_in_easing(progress: float) -> float:
	var normalized := clampf(progress, 0.0, 1.0)
	var lower := 0.0
	var upper := 1.0
	var parameter := normalized
	for iteration in 10:
		if _cubic_bezier_axis(parameter, 0.4, 0.2) < normalized:
			lower = parameter
		else:
			upper = parameter
		parameter = (lower + upper) * 0.5
	return _cubic_bezier_axis(parameter, 0.0, 1.0)

func _cubic_bezier_axis(parameter: float, first_control: float, second_control: float) -> float:
	var inverse := 1.0 - parameter
	return 3.0 * inverse * inverse * parameter * first_control \
		+ 3.0 * inverse * parameter * parameter * second_control \
		+ parameter * parameter * parameter

func _get_visual_order() -> Array[int]:
	var order: Array[int] = []
	if _podium == null:
		return order
	var count := _podium.entries.size()
	var preferred: Array[int] = []
	match count:
		4:
			preferred.assign([3, 1, 0, 2])
		3:
			preferred.assign([1, 0, 2])
		2:
			preferred.assign([1, 0])
		_:
			for index in count:
				preferred.append(index)
	for index in preferred:
		if index >= 0 and index < count:
			order.append(index)
	return order

func _get_entries_layer() -> Control:
	if _stages_root == null:
		return null
	var layer := _stages_root.get_meta("entries_layer", null) as Control
	if not is_instance_valid(layer):
		layer = _stages_root.get_node_or_null("PodiumEntries") as Control
	return layer

func _get_player_texture(player_id: String) -> Texture2D:
	if _host != null and _host.has_method("get_player_character_texture"):
		var supplied_texture = _host.call("get_player_character_texture", player_id) as Texture2D
		if supplied_texture != null:
			return supplied_texture
	return DEFAULT_PLAYER_TEXTURES.get(player_id, DEFAULT_PLAYER_TEXTURES["P1"]) as Texture2D

func _rank_texture(rank: int, is_team: bool = false) -> Texture2D:
	if is_team:
		return TEAM_RANK_TEXTURES[clampi(rank, 1, TEAM_RANK_TEXTURES.size()) - 1]
	return RANK_TEXTURES[clampi(rank, 1, RANK_TEXTURES.size()) - 1]

func _frame_aspect_ratio(is_team: bool) -> float:
	if not is_team:
		return FRAME_ASPECT_RATIO
	return 0.78 if _compact else 1.10

func _frame_height_scale(rank: int) -> float:
	match rank:
		1:
			return 1.04
		2:
			return 1.08
		3:
			return 1.00
		_:
			return 0.90

func _character_base_offset(rank: int, is_team: bool, base_height: float) -> float:
	if not is_team:
		return 11.0
	if _compact:
		return base_height * 0.18 - 9.0
	return base_height * (0.18 if rank == 1 else 0.20) + (21.0 if rank == 1 else 6.0)

func _make_label(value: String, font_size: int, color: Color, bold: bool) -> Label:
	var label := Label.new()
	label.text = value
	label.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	label.add_theme_font_size_override("font_size", font_size)
	label.add_theme_color_override("font_color", color)
	label.text_overrun_behavior = TextServer.OVERRUN_TRIM_ELLIPSIS
	label.clip_text = true
	if bold:
		label.add_theme_color_override("font_shadow_color", Color(0.0, 0.0, 0.0, 0.22))
		label.add_theme_constant_override("shadow_offset_x", 1)
		label.add_theme_constant_override("shadow_offset_y", 1)
	label.mouse_filter = Control.MOUSE_FILTER_IGNORE
	return label

func _on_viewport_size_changed() -> void:
	if not is_inside_tree():
		return
	set_anchors_preset(Control.PRESET_TOP_LEFT)
	queue_redraw()
	refresh_layout(get_viewport_rect().size)

func _format_entry(entry) -> String:
	return "%d. %s — %d pts" % [int(entry.rank), str(entry.display_name), int(entry.points)]
