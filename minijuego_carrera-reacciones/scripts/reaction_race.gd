class_name ReactionRace
extends Node2D

signal match_finished(winner_player: int)
signal standings_ready(standings: Array[Dictionary])

const StandingsModel = preload("res://scripts/race_standings.gd")
var standings_model: RaceStandings = StandingsModel.new()
var round_reaction_us: Array[int] = [-1, -1, -1, -1]

@export_range(2, 4) var player_count: int = 4
@export var auto_start: bool = true
var world_speed: float = 0.0
var lane_scroll_offsets: Array[float] = [0.0, 0.0, 0.0, 0.0]
var event_lane_offsets: Array[float] = [0.0, 0.0, 0.0, 0.0]
var event_scenery_offset: float = 0.0
@export_range(0.5, 15.0, 0.1) var event_wait_min: float = 2.0
@export_range(0.5, 15.0, 0.1) var event_wait_max: float = 6.0
var event_interval: float = 4.0
var event_random: RandomNumberGenerator = RandomNumberGenerator.new()
const INITIAL_REACTION = 1.0
const REACTION_FACTOR = 0.9
const EARLY_BRAKE_LOCK_US = 500000
var brake_locked_until_us: Array[int] = [0, 0, 0, 0]
const ALIGNED_X = 400.0
const OBSTACLE_ENTRY_X = 1272.0 # Eight pixels visible at the 1280-wide right edge.
const CAR_HALF_WIDTH = 87.04
const OBSTACLE_CONTACT_X = ALIGNED_X + CAR_HALF_WIDTH
const APPROACH_DISTANCE = OBSTACLE_ENTRY_X - OBSTACLE_CONTACT_X
const RESULT_DURATION = 1.5
const ALIGN_DURATION = 0.6
const COLORS = [Color("ef526b"), Color("428dff"), Color("65c85b"), Color("ffd04c")]
const LANE_HEIGHT = 144.0
const LANE_SOURCE_Y = 166.0
const LANE_AREA_TOP = 0.0
const LANE_AREA_BOTTOM = 900.0
const CAR_LANE_Y = 51.0
var lane_sprites: Array[Sprite2D] = []
# Only the upper sky/cloud band expands; buildings keep their original scale.
const CLOUD_SOURCE_HEIGHT = 70.0
var skyline_source_y: float = CLOUD_SOURCE_HEIGHT
var skyline_height: float = LANE_SOURCE_Y - CLOUD_SOURCE_HEIGHT
@onready var clouds: Sprite2D = $Clouds
enum Phase { DRIVING, REACTING, RESULTS, ALIGNING, FINISHED }
var round_number: int = 1
var reaction_limit: float = INITIAL_REACTION
var eliminated: Array[bool] = [false, false, false, false]
var repeat_round: bool = false
var phase: Phase = Phase.DRIVING
var phase_time: float = 0.0
var event_started_us: int = 0
var scroll_offset: float = 0.0
var cars: Array[Sprite2D] = []
var brakes: Array[TouchScreenButton] = []

const HazardCatalog = preload("res://scripts/road_hazard_catalog.gd")
var hazard_catalog: RoadHazardCatalog = HazardCatalog.new()
var current_hazard: int = 0
var obstacles: Array[Node2D] = []
var obstacle_visuals: Array[Sprite2D] = []
var resolved: Array[bool] = [false, false, false, false]
var crashed: Array[bool] = [false, false, false, false]
var previous_press: Array[bool] = [false, false, false, false]
var alignment_start: Array[float] = [0.0, 0.0, 0.0, 0.0]
@onready var background: Sprite2D = $Background


func _ready() -> void:
	event_random.randomize()
	for i: int in range(4):
		cars.append(get_node("Cars/Car%d" % (i + 1)) as Sprite2D)
		brakes.append(get_node("Brakes/Brake%d" % (i + 1)) as TouchScreenButton)
		obstacles.append(get_node("Events/Obstacle%d" % (i + 1)) as Node2D)
		obstacle_visuals.append(obstacles[i].get_node("Visual") as Sprite2D)
		hazard_catalog.configure_visual(obstacle_visuals[i], current_hazard)
		lane_sprites.append(get_node("Lanes/Lane%d" % (i + 1)) as Sprite2D)
	if auto_start:
		start_match(player_count)
	else:
		phase = Phase.FINISHED
		set_process(false)
		hide()

func survivor_count() -> int:
	var count: int = 0
	for i: int in range(player_count):
		if not eliminated[i]:
			count += 1
	return count

# Integration entry point: call after adding the minigame scene to the tree.
# Set auto_start=false before add_child() to configure it from the host app.
func start_match(count: int) -> void:
	player_count = clampi(count, 2, 4)
	show()
	set_process(true)
	restart_match()

# Final ordered results, copied for the host. Empty before the match finishes.
func get_standings() -> Array[Dictionary]:
	return standings_model.get_standings()

func restart_match() -> void:
	standings_model.reset(player_count)
	round_number = 1
	reaction_limit = INITIAL_REACTION
	repeat_round = false
	scroll_offset = 0.0
	for i: int in range(4):
		lane_scroll_offsets[i] = 0.0
		event_lane_offsets[i] = 0.0
	layout_lanes()
	update_environment_scroll()
	$HUD/Winner.visible = false
	for i: int in range(4):
		eliminated[i] = false
		brake_locked_until_us[i] = 0
	reset_driving()

# Layout uses the initial player_count, never the number of survivors.
func layout_lanes() -> void:
	var group_height: float = float(player_count) * LANE_HEIGHT
	var group_top: float = (LANE_AREA_TOP + LANE_AREA_BOTTOM - group_height) * 0.5
	skyline_source_y = CLOUD_SOURCE_HEIGHT
	skyline_height = LANE_SOURCE_Y - CLOUD_SOURCE_HEIGHT
	background.position.y = group_top - skyline_height
	clouds.position.y = 0.0
	clouds.scale.y = (background.position.y - clouds.position.y) / CLOUD_SOURCE_HEIGHT
	$SkyFill.size.y = group_top
	for i: int in range(4):
		var exists: bool = i < player_count
		lane_sprites[i].visible = exists
		var lane_top: float = group_top + float(i) * LANE_HEIGHT
		lane_sprites[i].position.y = lane_top
		cars[i].position.y = lane_top + CAR_LANE_Y
		obstacles[i].position.y = cars[i].position.y + 44.0

func update_environment_scroll() -> void:
	clouds.region_rect = Rect2(scroll_offset, 0.0, 1280.0, CLOUD_SOURCE_HEIGHT)
	background.region_rect = Rect2(scroll_offset, skyline_source_y, 1280.0, skyline_height)
	for i: int in range(4):
		lane_sprites[i].region_rect = Rect2(lane_scroll_offsets[i], LANE_SOURCE_Y, 1280.0, LANE_HEIGHT)

func advance_driving_world(delta: float) -> void:
	var distance: float = world_speed * delta
	scroll_offset = fposmod(scroll_offset + distance, 1280.0)
	# Every initial lane scrolls, including lanes whose player was eliminated.
	for i: int in range(player_count):
		lane_scroll_offsets[i] = fposmod(lane_scroll_offsets[i] + distance, 1280.0)
	update_environment_scroll()

# The obstacle and its asphalt share exactly the same world displacement.
# Freeze both on the same timestamp when this player brakes.
func update_player_approach(index: int, elapsed: float) -> void:
	var distance: float = world_speed * clampf(elapsed, 0.0, reaction_limit)
	lane_scroll_offsets[index] = fposmod(event_lane_offsets[index] + distance, 1280.0)
	obstacles[index].position.x = OBSTACLE_ENTRY_X - distance
	cars[index].position.x = ALIGNED_X

func is_braking(index: int) -> bool:
	return Input.is_action_pressed("brake_%d" % (index + 1)) or brakes[index].is_pressed()

func lock_remaining(index: int) -> float:
	return maxf(0.0, float(brake_locked_until_us[index] - Time.get_ticks_usec()) / 1000000.0)

func check_early_brakes() -> void:
	for i: int in range(player_count):
		if eliminated[i]:
			continue
		var pressed: bool = is_braking(i)
		if pressed and not previous_press[i]:
			brake_locked_until_us[i] = Time.get_ticks_usec() + EARLY_BRAKE_LOCK_US
		previous_press[i] = pressed

func set_player_count(count: int) -> void:
	start_match(count)

func choose_event_interval() -> float:
	# Keep the range safe even if values are reversed or assigned from code.
	var lower: float = maxf(0.5, minf(event_wait_min, event_wait_max))
	var upper: float = maxf(lower, maxf(event_wait_min, event_wait_max))
	return event_random.randf_range(lower, upper)

func reset_driving() -> void:
	phase = Phase.DRIVING
	phase_time = 0.0
	# Sample once, not every frame; repeats and restarts get a fresh wait too.
	event_interval = choose_event_interval()
	world_speed = APPROACH_DISTANCE / reaction_limit

	for i: int in range(4):
		var active: bool = i < player_count and not eliminated[i]
		if active:
			cars[i].position.x = ALIGNED_X
		cars[i].visible = active
		cars[i].modulate = COLORS[i]
		brakes[i].visible = active
		brakes[i].modulate = COLORS[i]
		var caption: Label = get_node("HUD/BrakeCaption%d" % (i + 1)) as Label
		caption.visible = active
		obstacles[i].visible = false
		obstacles[i].position.x = OBSTACLE_ENTRY_X
		resolved[i] = false
		crashed[i] = false
		round_reaction_us[i] = -1
		previous_press[i] = is_braking(i)

func begin_event() -> void:
	# Pick once per event, before starting the shared reaction clock.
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
		if eliminated[i]:
			continue
		obstacles[i].position.x = OBSTACLE_ENTRY_X
		obstacles[i].visible = true
		previous_press[i] = is_braking(i)

func resolve_player(index: int, reaction: float, collision: bool) -> void:
	resolved[index] = true
	crashed[index] = collision
	# Count only genuine successful reactions, never the capped collision deadline.
	if not collision:
		round_reaction_us[index] = int(reaction * 1000000.0 + 0.5)
	update_player_approach(index, reaction)

# Resolve eliminations together, never while iterating player inputs.
func evaluate_round() -> void:
	var survivors: int = 0
	for i: int in range(player_count):
		if not eliminated[i] and not crashed[i]:
			survivors += 1
	repeat_round = survivors == 0
	standings_model.commit_round(round_number, round_reaction_us, crashed)
	if not repeat_round:
		for i: int in range(player_count):
			if not eliminated[i] and crashed[i]:
				eliminated[i] = true
				brakes[i].visible = false
				var caption: Label = get_node("HUD/BrakeCaption%d" % (i + 1)) as Label
				caption.visible = false

func finish_match() -> void:
	if phase == Phase.FINISHED:
		return
	phase = Phase.FINISHED
	var winner_player: int = 0
	for i: int in range(player_count):
		obstacles[i].visible = false
		brakes[i].visible = false
		var caption: Label = get_node("HUD/BrakeCaption%d" % (i + 1)) as Label
		caption.visible = false
		cars[i].visible = not eliminated[i]
		cars[i].modulate = COLORS[i]
		if not eliminated[i]:
			winner_player = i + 1
			$HUD/Winner.text = "¡GANA EL JUGADOR %d!" % winner_player
			$HUD/Winner.modulate = COLORS[i]
	$HUD/Winner.visible = true
	standings_model.finalize(winner_player)
	# Results are ready before the existing completion notification is emitted.
	standings_ready.emit(get_standings())
	# 1-based player identifier; only the host decides what screen comes next.
	match_finished.emit(winner_player)

func _process(delta: float) -> void:
	phase_time += delta
	match phase:
		Phase.DRIVING:
			check_early_brakes()
			advance_driving_world(delta)
			if phase_time >= event_interval:
				begin_event()
		Phase.REACTING:
			var elapsed: float = float(Time.get_ticks_usec() - event_started_us) / 1000000.0
			scroll_offset = fposmod(event_scenery_offset + world_speed * clampf(elapsed, 0.0, reaction_limit), 1280.0)
			var all_resolved: bool = true
			for i: int in range(player_count):
				if eliminated[i]:
					# Follow the world camera without accepting input or spawning hazards.
					lane_scroll_offsets[i] = fposmod(event_lane_offsets[i] + world_speed * clampf(elapsed, 0.0, reaction_limit), 1280.0)
					continue
				var pressed: bool = is_braking(i)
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
					cars[i].modulate = COLORS[i]
					cars[i].visible = not eliminated[i]
					alignment_start[i] = cars[i].position.x
		Phase.ALIGNING:
			for i: int in range(player_count):
				if not eliminated[i]:
					cars[i].position.x = lerpf(alignment_start[i], ALIGNED_X, clampf(phase_time / ALIGN_DURATION, 0.0, 1.0))
			if phase_time >= ALIGN_DURATION:
				if survivor_count() == 1:
					finish_match()
				else:
					if not repeat_round:
						round_number += 1
						reaction_limit *= REACTION_FACTOR
					reset_driving()
	for i: int in range(player_count):
		if not eliminated[i]:
			if lock_remaining(i) > 0.0 and (phase == Phase.DRIVING or phase == Phase.REACTING):
				brakes[i].modulate = COLORS[i].darkened(0.55)
			else:
				brakes[i].modulate = COLORS[i].darkened(0.25) if is_braking(i) else COLORS[i]

func _notification(what: int) -> void:
	if what == NOTIFICATION_APPLICATION_FOCUS_OUT:
		for i: int in range(4):
			Input.action_release("brake_%d" % (i + 1))
