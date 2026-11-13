class_name ReactionRace
extends Node2D

signal match_finished(winner_player: int)
signal standings_ready(standings: Array[Dictionary])

const MinigameConnectorType = preload("res://addons/vial_minigame_framework/connector/minigame_connector.gd")
const RoundContextType = preload("res://addons/vial_minigame_framework/core/models/round_context.gd")
const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")
const AudioControllerScript = preload("res://minigames/carrera-reacciones/scripts/audio_controller.gd")
const HazardCatalog = preload("res://minigames/carrera-reacciones/scripts/road_hazard_catalog.gd")

var round_reaction_us: Array[int] = [-1, -1, -1, -1]
var player_colors: Array[Color] = [Color.WHITE, Color.WHITE, Color.WHITE, Color.WHITE]

@export_range(2, 4) var player_count: int = 4
@export var auto_start: bool = false
@export_range(0.5, 15.0, 0.1) var event_wait_min: float = 2.0
@export_range(0.5, 15.0, 0.1) var event_wait_max: float = 6.0

const INITIAL_REACTION := 1.0
const REACTION_FACTOR := 0.88
const EVENT_INTERVAL_FACTOR := 0.92
const TOTAL_SUBROUNDS := 5
const EARLY_BRAKE_LOCK_US := 500000
const ALIGNED_X := 400.0
const CAR_HALF_WIDTH := 87.04
const OBSTACLE_CONTACT_X := ALIGNED_X + CAR_HALF_WIDTH
const RESULT_DURATION := 1.5
const ALIGN_DURATION := 0.6
const CORNER_COLORS := {
	0: Color("#9B5AA1"), # bottom-right
	1: Color("#F05254"), # bottom-left
	2: Color("#DB191B"), # top-left
	3: Color("#621A66"), # top-right
}
const FALLBACK_COLORS := [Color("#9B5AA1"), Color("#F05254"), Color("#DB191B"), Color("#621A66")]
const LANE_HEIGHT := 144.0
const LANE_SOURCE_Y := 166.0
const LANE_AREA_TOP := 0.0
const LANE_AREA_BOTTOM := 900.0
const CAR_LANE_Y := 51.0
const CLOUD_SOURCE_HEIGHT := 70.0

enum Phase { DRIVING, REACTING, RESULTS, ALIGNING, FINISHED }

@onready var clouds: Sprite2D = $Clouds
@onready var background: Sprite2D = $Background
@onready var landscape: ColorRect = $LandscapeBase
@onready var sky_fill: ColorRect = $SkyFill
@onready var hud: Control = $HUD
@onready var instruction_label: Label = $HUD/Instruction
@onready var round_label: Label = $HUD/Round
@onready var player_labels: Array[Label] = [
	$HUD/PlayerLabel1,
	$HUD/PlayerLabel2,
	$HUD/PlayerLabel3,
	$HUD/PlayerLabel4,
]

var _connector: MinigameConnectorType
var _round_context: RoundContextType
var _audio: Node
var _player_ids: Array[String] = []
var _player_points: Array[int] = [0, 0, 0, 0]
var _reaction_totals_us: Array[int] = [0, 0, 0, 0]
var _final_standings: Array[Dictionary] = []
var _result_submitted := false
var world_speed := 0.0
var lane_scroll_offsets: Array[float] = [0.0, 0.0, 0.0, 0.0]
var event_lane_offsets: Array[float] = [0.0, 0.0, 0.0, 0.0]
var event_scenery_offset := 0.0
var event_interval := 4.0
var event_random := RandomNumberGenerator.new()
var _layout_width := 1280.0
var _obstacle_entry_x := 1272.0
var skyline_source_y := CLOUD_SOURCE_HEIGHT
var skyline_height := LANE_SOURCE_Y - CLOUD_SOURCE_HEIGHT
var round_number := 1
var reaction_limit := INITIAL_REACTION
var phase: Phase = Phase.FINISHED
var phase_time := 0.0
var event_started_us := 0
var scroll_offset := 0.0
var cars: Array[Sprite2D] = []
var lane_sprites: Array[Sprite2D] = []
var obstacles: Array[Node2D] = []
var obstacle_visuals: Array[Sprite2D] = []
var resolved: Array[bool] = [false, false, false, false]
var crashed: Array[bool] = [false, false, false, false]
var previous_press: Array[bool] = [false, false, false, false]
var brake_locked_until_us: Array[int] = [0, 0, 0, 0]
var alignment_start: Array[float] = [0.0, 0.0, 0.0, 0.0]
var hazard_catalog: RoadHazardCatalog = HazardCatalog.new()
var current_hazard := 0


func _ready() -> void:
	event_random.randomize()
	for i: int in range(4):
		cars.append(get_node("Cars/Car%d" % (i + 1)) as Sprite2D)
		obstacles.append(get_node("Events/Obstacle%d" % (i + 1)) as Node2D)
		obstacle_visuals.append(obstacles[i].get_node("Visual") as Sprite2D)
		hazard_catalog.configure_visual(obstacle_visuals[i], current_hazard)
		lane_sprites.append(get_node("Lanes/Lane%d" % (i + 1)) as Sprite2D)

	_connector = get_node_or_null("Connector") as MinigameConnectorType
	if _connector == null:
		push_error("Carrera de Reacciones necesita un MinigameConnector.")
		return
	_connector.round_context_received.connect(_on_round_context_received)
	_connector.corner_action_pressed.connect(_on_corner_action_pressed)
	_audio = AudioControllerScript.new()
	_audio.name = "AudioController"
	add_child(_audio)
	get_viewport().size_changed.connect(_update_layout)
	_update_layout()
	set_process(false)

	if auto_start:
		var context := _connector.get_round_context()
		if context != null:
			_on_round_context_received(context)


func _on_round_context_received(context: RoundContextType) -> void:
	_round_context = context
	_player_ids = _connector.get_active_player_ids()
	if _player_ids.size() < 2 or _player_ids.size() > 4:
		push_error("Carrera de Reacciones recibió una cantidad de jugadores no válida.")
		return
	player_count = _player_ids.size()
	for i: int in range(4):
		if i < player_count:
			var seat := _connector.get_player_seat(_player_ids[i])
			player_colors[i] = CORNER_COLORS.get(seat, FALLBACK_COLORS[i])
			var display_name := _connector.get_player_display_name(_player_ids[i]).strip_edges()
			player_labels[i].text = display_name if not display_name.is_empty() else "JUGADOR %d" % (i + 1)
			_style_player_label(player_labels[i], player_colors[i])
	_update_layout()
	_result_submitted = false
	_audio.call("start_round")
	restart_match()


func get_standings() -> Array[Dictionary]:
	return _final_standings.duplicate(true)


func restart_match() -> void:
	_player_points = [0, 0, 0, 0]
	_reaction_totals_us = [0, 0, 0, 0]
	_final_standings.clear()
	set_process(true)
	round_number = 1
	reaction_limit = INITIAL_REACTION
	scroll_offset = 0.0
	for i: int in range(4):
		lane_scroll_offsets[i] = 0.0
		event_lane_offsets[i] = 0.0
	layout_lanes()
	update_environment_scroll()
	for i: int in range(4):
		brake_locked_until_us[i] = 0
	reset_driving()
	_update_round_label()


func layout_lanes() -> void:
	var group_height := float(player_count) * LANE_HEIGHT
	var group_top := (LANE_AREA_TOP + LANE_AREA_BOTTOM - group_height) * 0.5
	skyline_source_y = CLOUD_SOURCE_HEIGHT
	skyline_height = LANE_SOURCE_Y - CLOUD_SOURCE_HEIGHT
	background.position.y = group_top - skyline_height
	clouds.position.y = 0.0
	clouds.scale.y = (background.position.y - clouds.position.y) / CLOUD_SOURCE_HEIGHT
	sky_fill.size = Vector2(_layout_width, group_top)
	for i: int in range(4):
		var exists := i < player_count
		lane_sprites[i].visible = exists
		var lane_top := group_top + float(i) * LANE_HEIGHT
		lane_sprites[i].position.y = lane_top
		cars[i].position.y = lane_top + CAR_LANE_Y
		obstacles[i].position.y = cars[i].position.y + 44.0
		player_labels[i].visible = exists and not _player_ids.is_empty()
		player_labels[i].position = Vector2(20.0, lane_top + 5.0)
		player_labels[i].size = Vector2(280.0, 44.0)
	_update_round_label()
	round_label.position = Vector2((_layout_width - 300.0) * 0.5, 56.0)
	instruction_label.position = Vector2((_layout_width - 820.0) * 0.5, 12.0)
	hud.size = Vector2(_layout_width, LANE_AREA_BOTTOM)


func _style_player_label(label: Label, corner_color: Color) -> void:
	var plate := StyleBoxFlat.new()
	plate.bg_color = Color("#111827")
	plate.border_color = corner_color
	plate.set_border_width_all(3)
	plate.set_corner_radius_all(9)
	plate.content_margin_left = 10.0
	plate.content_margin_right = 10.0
	plate.content_margin_top = 2.0
	plate.content_margin_bottom = 2.0
	label.add_theme_stylebox_override("normal", plate)
	label.add_theme_color_override("font_color", Color.WHITE)
	label.add_theme_color_override("font_outline_color", Color("#090D18"))
	label.add_theme_color_override("font_shadow_color", Color(0.0, 0.0, 0.0, 0.9))
	label.add_theme_constant_override("outline_size", 3)
	label.add_theme_constant_override("shadow_offset_x", 2)
	label.add_theme_constant_override("shadow_offset_y", 3)
	label.add_theme_font_size_override("font_size", 26)


func update_environment_scroll() -> void:
	clouds.region_rect = Rect2(scroll_offset, 0.0, _layout_width, CLOUD_SOURCE_HEIGHT)
	background.region_rect = Rect2(scroll_offset, skyline_source_y, _layout_width, skyline_height)
	for i: int in range(4):
		lane_sprites[i].region_rect = Rect2(lane_scroll_offsets[i], LANE_SOURCE_Y, _layout_width, LANE_HEIGHT)


func advance_driving_world(delta: float) -> void:
	var distance := world_speed * delta
	scroll_offset = fposmod(scroll_offset + distance, 1280.0)
	for i: int in range(player_count):
		lane_scroll_offsets[i] = fposmod(lane_scroll_offsets[i] + distance, 1280.0)
	update_environment_scroll()


func update_player_approach(index: int, elapsed: float) -> void:
	var distance := world_speed * clampf(elapsed, 0.0, reaction_limit)
	lane_scroll_offsets[index] = fposmod(event_lane_offsets[index] + distance, 1280.0)
	obstacles[index].position.x = _obstacle_entry_x - distance
	cars[index].position.x = ALIGNED_X


func is_braking(index: int) -> bool:
	return Input.is_action_pressed("brake_%d" % (index + 1))


func lock_remaining(index: int) -> float:
	return maxf(0.0, float(brake_locked_until_us[index] - Time.get_ticks_usec()) / 1000000.0)


func check_early_brakes() -> void:
	for i: int in range(player_count):
		var pressed := is_braking(i)
		if pressed and not previous_press[i]:
			_apply_early_brake(i)
		previous_press[i] = pressed


func _apply_early_brake(index: int) -> void:
	brake_locked_until_us[index] = Time.get_ticks_usec() + EARLY_BRAKE_LOCK_US
	if is_instance_valid(_audio):
		_audio.call("play_sfx", "early_brake")


func _on_corner_action_pressed(player_id: String) -> void:
	var index := _player_ids.find(player_id)
	if index < 0 or index >= player_count:
		return
	if phase == Phase.DRIVING:
		_apply_early_brake(index)
		return
	if phase != Phase.REACTING or resolved[index] or lock_remaining(index) > 0.0:
		return
	var elapsed := float(Time.get_ticks_usec() - event_started_us) / 1000000.0
	if elapsed >= reaction_limit:
		resolve_player(index, reaction_limit, true)
	else:
		resolve_player(index, elapsed, false)


func set_player_count(count: int) -> void:
	player_count = clampi(count, 2, 4)
	restart_match()


func choose_event_interval() -> float:
	var lower := maxf(0.5, minf(event_wait_min, event_wait_max))
	var upper := maxf(lower, maxf(event_wait_min, event_wait_max))
	var speed_scale := pow(EVENT_INTERVAL_FACTOR, float(maxi(round_number - 1, 0)))
	return event_random.randf_range(lower, upper) * speed_scale


func reset_driving() -> void:
	phase = Phase.DRIVING
	phase_time = 0.0
	event_interval = choose_event_interval()
	var approach_distance := _obstacle_entry_x - OBSTACLE_CONTACT_X
	world_speed = approach_distance / reaction_limit
	for i: int in range(4):
		var active := i < player_count
		cars[i].position.x = ALIGNED_X
		cars[i].visible = active
		cars[i].modulate = player_colors[i]
		player_labels[i].visible = active and not _player_ids.is_empty()
		obstacles[i].visible = false
		obstacles[i].position.x = _obstacle_entry_x
		resolved[i] = false
		crashed[i] = false
		round_reaction_us[i] = -1
		brake_locked_until_us[i] = 0
		previous_press[i] = is_braking(i)
	_update_round_label()


func begin_event() -> void:
	current_hazard = hazard_catalog.choose()
	for visual: Sprite2D in obstacle_visuals:
		hazard_catalog.configure_visual(visual, current_hazard)
	phase = Phase.REACTING
	phase_time = 0.0
	event_started_us = Time.get_ticks_usec()
	event_scenery_offset = scroll_offset
	for i: int in range(4):
		event_lane_offsets[i] = lane_scroll_offsets[i]
	for i: int in range(player_count):
		obstacles[i].position.x = _obstacle_entry_x
		obstacles[i].visible = true
		previous_press[i] = is_braking(i)
	if is_instance_valid(_audio):
		_audio.call("play_sfx", "obstacle_warning")


func resolve_player(index: int, reaction: float, collision: bool) -> void:
	resolved[index] = true
	crashed[index] = collision
	if collision:
		if is_instance_valid(_audio):
			_audio.call("play_sfx", "collision")
	else:
		round_reaction_us[index] = int(reaction * 1000000.0 + 0.5)
		_player_points[index] += 1
		_reaction_totals_us[index] += round_reaction_us[index]
		if _connector != null and not _player_ids.is_empty():
			_connector.notify_points_awarded(_player_ids[index], 1)
		if is_instance_valid(_audio):
			_audio.call("play_sfx", "brake")
	update_player_approach(index, reaction)


func evaluate_round() -> void:
	# Each subround is scored independently; a collision costs that round only.
	_update_round_label()


func finish_match() -> void:
	if phase == Phase.FINISHED:
		return
	phase = Phase.FINISHED
	_final_standings = _build_final_standings()
	var winner_player := int(_final_standings[0].get("player_id", 1)) if not _final_standings.is_empty() else 1
	for i: int in range(player_count):
		obstacles[i].visible = false
		cars[i].visible = true
		cars[i].modulate = player_colors[i]
	var final_standings := get_standings()
	standings_ready.emit(final_standings)
	_submit_multiplayer_result(final_standings)
	if is_instance_valid(_audio):
		_audio.call("stop_music")
		_audio.call("play_sfx", "victory")
	match_finished.emit(winner_player)


func _build_final_standings() -> Array[Dictionary]:
	var ranked: Array[Dictionary] = []
	for i: int in range(player_count):
		ranked.append({
			"player_id": i + 1,
			"points": _player_points[i],
			"reaction_total_us": _reaction_totals_us[i],
		})
	ranked.sort_custom(func(left: Dictionary, right: Dictionary) -> bool:
		if int(left.points) != int(right.points):
			return int(left.points) > int(right.points)
		if int(left.reaction_total_us) != int(right.reaction_total_us):
			return int(left.reaction_total_us) < int(right.reaction_total_us)
		return int(left.player_id) < int(right.player_id)
	)
	var standings: Array[Dictionary] = []
	var place := 1
	for index: int in range(ranked.size()):
		if index > 0:
			var previous: Dictionary = ranked[index - 1]
			var current: Dictionary = ranked[index]
			if int(current.points) != int(previous.points) or int(current.reaction_total_us) != int(previous.reaction_total_us):
				place = index + 1
		standings.append({
			"player_id": int(ranked[index].player_id),
			"place": place,
			"points": int(ranked[index].points),
			"reaction_total_ms": float(ranked[index].reaction_total_us) / 1000.0,
		})
	return standings


func _submit_multiplayer_result(final_standings: Array[Dictionary]) -> void:
	if _connector == null or _result_submitted or _connector.is_individual_mode():
		return
	_result_submitted = true
	var recipients := _connector.get_score_recipient_ids()
	if recipients.size() < 2 or recipients.size() > 4:
		push_error("Carrera de Reacciones recibió una lista de puntuación no válida.")
		return
	var internal_scores: Dictionary = {}
	for recipient_id in recipients:
		if recipient_id.strip_edges().is_empty() or internal_scores.has(recipient_id):
			push_error("Carrera de Reacciones recibió un destinatario duplicado o vacío.")
			return
		internal_scores[recipient_id] = 0
	for standing in final_standings:
		var player_index := int(standing.get("player_id", 0)) - 1
		if player_index < 0 or player_index >= _player_ids.size():
			push_error("Carrera de Reacciones generó un jugador fuera de rango.")
			return
		var recipient_id := _connector.get_score_recipient_id(_player_ids[player_index])
		if not internal_scores.has(recipient_id):
			push_error("Carrera de Reacciones no pudo asignar un destinatario al jugador.")
			return
		var place := int(standing.get("place", 0))
		if place < 1 or place > player_count:
			push_error("Carrera de Reacciones generó un puesto fuera de rango.")
			return
		internal_scores[recipient_id] = int(internal_scores[recipient_id]) + (player_count + 1 - place)

	var result := _result_from_internal_scores(recipients, internal_scores)
	if result == null:
		push_error("Carrera de Reacciones no pudo normalizar el resultado de la ronda.")
		return
	var receipt = _connector.submit_multiplayer_result(result)
	if not receipt.accepted:
		push_error("El marco rechazó el resultado de Carrera de Reacciones: %s" % receipt.message)


static func _result_from_internal_scores(
		recipient_ids: Array[String],
		internal_scores: Dictionary
) -> MultiplayerRoundResultType:
	if recipient_ids.size() < 2 or recipient_ids.size() > 4 or internal_scores.size() != recipient_ids.size():
		return null
	var seen: Dictionary = {}
	var ranked: Array[Dictionary] = []
	for recipient_id in recipient_ids:
		if recipient_id.strip_edges().is_empty() or seen.has(recipient_id) or not internal_scores.has(recipient_id):
			return null
		var local_score: Variant = internal_scores[recipient_id]
		if typeof(local_score) != TYPE_INT:
			return null
		seen[recipient_id] = true
		ranked.append({"recipient_id": recipient_id, "score": int(local_score)})
	ranked.sort_custom(func(left: Dictionary, right: Dictionary) -> bool:
		return int(left.score) > int(right.score)
	)
	var result := MultiplayerRoundResultType.new()
	var previous_score := -1
	var previous_points := 0
	for index in range(ranked.size()):
		var local_score := int(ranked[index].score)
		var points := previous_points if index > 0 and local_score == previous_score else 4 - index
		if points < 1:
			return null
		var entry := ScoreEntryType.new()
		entry.recipient_id = str(ranked[index].recipient_id)
		entry.points = points
		result.entries.append(entry)
		previous_score = local_score
		previous_points = points
	return result


func _process(delta: float) -> void:
	phase_time += delta
	match phase:
		Phase.DRIVING:
			check_early_brakes()
			advance_driving_world(delta)
			if phase_time >= event_interval:
				begin_event()
		Phase.REACTING:
			var elapsed := float(Time.get_ticks_usec() - event_started_us) / 1000000.0
			scroll_offset = fposmod(event_scenery_offset + world_speed * clampf(elapsed, 0.0, reaction_limit), 1280.0)
			var all_resolved := true
			for i: int in range(player_count):
				var pressed := is_braking(i)
				if not resolved[i]:
					if elapsed >= reaction_limit:
						resolve_player(i, reaction_limit, true)
					elif pressed and not previous_press[i] and lock_remaining(i) <= 0.0:
						resolve_player(i, elapsed, false)
					else:
						update_player_approach(i, elapsed)
						all_resolved = false
				previous_press[i] = pressed
			update_environment_scroll()
			if all_resolved:
				phase = Phase.RESULTS
				phase_time = 0.0
				evaluate_round()
		Phase.RESULTS:
			for i: int in range(player_count):
				if crashed[i]:
					cars[i].modulate.a = 0.15 if int(phase_time / 0.12) % 2 == 0 else 1.0
			if phase_time >= RESULT_DURATION:
				phase = Phase.ALIGNING
				phase_time = 0.0
				for i: int in range(player_count):
					obstacles[i].visible = false
					cars[i].modulate = player_colors[i]
					cars[i].visible = true
					alignment_start[i] = cars[i].position.x
		Phase.ALIGNING:
			for i: int in range(player_count):
				cars[i].position.x = lerpf(alignment_start[i], ALIGNED_X, clampf(phase_time / ALIGN_DURATION, 0.0, 1.0))
			if phase_time >= ALIGN_DURATION:
				if round_number >= TOTAL_SUBROUNDS:
					finish_match()
				else:
					round_number += 1
					reaction_limit = maxf(0.35, reaction_limit * REACTION_FACTOR)
					reset_driving()
	for i: int in range(player_count):
		if phase != Phase.RESULTS:
			var locked := lock_remaining(i) > 0.0 and (phase == Phase.DRIVING or phase == Phase.REACTING)
			cars[i].modulate = player_colors[i].darkened(0.55) if locked else player_colors[i]
	_update_round_label()


func _update_round_label() -> void:
	var prefix := "RONDA %d / %d" % [round_number, TOTAL_SUBROUNDS]
	match phase:
		Phase.REACTING:
			round_label.text = "%s  •  ¡FRENA!" % prefix
		Phase.RESULTS:
			round_label.text = "%s  •  RESULTADO" % prefix
		Phase.FINISHED:
			round_label.text = "RESULTADO FINAL"
		_:
			round_label.text = prefix


func _update_layout() -> void:
	var viewport_size := get_viewport_rect().size
	var scale_factor := maxf(viewport_size.y / LANE_AREA_BOTTOM, 0.1)
	scale = Vector2.ONE * scale_factor
	position = Vector2.ZERO
	_layout_width = maxf(1280.0, viewport_size.x / scale_factor)
	_obstacle_entry_x = _layout_width - 8.0
	landscape.size = Vector2(_layout_width, LANE_AREA_BOTTOM)
	clouds.region_rect = Rect2(0.0, 0.0, _layout_width, CLOUD_SOURCE_HEIGHT)
	layout_lanes()
	update_environment_scroll()


func _notification(what: int) -> void:
	if what == NOTIFICATION_APPLICATION_FOCUS_OUT:
		for i: int in range(4):
			Input.action_release("brake_%d" % (i + 1))
