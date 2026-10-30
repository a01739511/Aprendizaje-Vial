
extends Node2D

signal event_spawned(event_type: String)
signal distraction_spawned
signal distraction_swiped

@onready var player = get_parent().get_node("Player")

var crosswalk_scene = preload("res://minigames/puntos-calma/scenes/crosswalk.tscn")
var calm_zone_scene = preload("res://minigames/puntos-calma/scenes/calm_zone.tscn")
var distraction_scene = preload("res://minigames/puntos-calma/scenes/distraction.tscn")

const DISTRACTION_SPAWN_POSITIONS = [
	Vector2(90, 150),
	Vector2(970, 150),
	Vector2(220, 290),
	Vector2(840, 290),
	Vector2(90, 430),
	Vector2(970, 430)
]

const PLAYER_TOP_Y := 570.0
const CROSSWALK_START_Y := -900.0
const CROSSWALK_END_Y := 720.0
const CROSSWALK_IDEAL_BRAKING_DISTANCE := 150.0
const CROSSWALK_BRAKING_SPEED := 80.0
const CALM_ZONE_INITIAL_BOTTOM_Y := -2600.0
const EXPECTED_DISTRACTION_RESPONSE_SECONDS := 1.5

var next_road_event := "crosswalk"
var road_event_active := false
var road_event_cooldown := 0.0
var road_event_delay := 3.0
var distraction_interval_min := 7.0
var distraction_interval_max := 11.0
var calm_zone_duration_seconds := 10.0
var calm_zone_grace_seconds := 3.0
var difficulty_level := 1
var max_active_distractions := 1
var is_running := false

var distraction_elapsed := 0.0
var distraction_interval := 8.0
var active_distractions: Array[Node2D] = []
var occupied_distraction_slots: Array[int] = []


func _ready():
	randomize()

func configure_difficulty(level: int) -> void:
	difficulty_level = clampi(level, 1, 5)
	match difficulty_level:
		1:
			max_active_distractions = 1
			distraction_interval_min = 7.0
			distraction_interval_max = 11.0
			calm_zone_duration_seconds = 10.0
			calm_zone_grace_seconds = 3.0
			road_event_delay = 3.0
		2:
			max_active_distractions = 3
			distraction_interval_min = 2.8
			distraction_interval_max = 3.4
			calm_zone_duration_seconds = 11.0
			calm_zone_grace_seconds = 2.0
			road_event_delay = 2.5
		3:
			max_active_distractions = 4
			distraction_interval_min = 1.9
			distraction_interval_max = 2.5
			calm_zone_duration_seconds = 12.0
			calm_zone_grace_seconds = 1.6
			road_event_delay = 2.0
		4:
			max_active_distractions = 5
			distraction_interval_min = 1.3
			distraction_interval_max = 1.8
			calm_zone_duration_seconds = 13.0
			calm_zone_grace_seconds = 1.3
			road_event_delay = 1.5
		5:
			max_active_distractions = 6
			distraction_interval_min = 0.9
			distraction_interval_max = 1.3
			calm_zone_duration_seconds = 14.0
			calm_zone_grace_seconds = 1.0
			road_event_delay = 1.2

func estimate_scoring_opportunities(
	timer_duration_seconds: float,
	normal_speed: float,
	success_ratio: float
) -> Dictionary:
	var duration := maxf(timer_duration_seconds, 0.0)
	var speed := maxf(normal_speed, 1.0)
	var success_rate := clampf(success_ratio, 0.0, 1.0)
	var average_distraction_interval := (distraction_interval_min + distraction_interval_max) * 0.5
	# Se estima una respuesta correcta cada 1.5 s. Si el intervalo es mayor,
	# primero se resuelve la ráfaga inicial; si es menor, el spawn sigue el ritmo de respuesta.
	var distractions := 0
	if EXPECTED_DISTRACTION_RESPONSE_SECONDS <= duration:
		distractions = max_active_distractions
		var initial_burst_resolution := EXPECTED_DISTRACTION_RESPONSE_SECONDS
		if average_distraction_interval >= EXPECTED_DISTRACTION_RESPONSE_SECONDS:
			initial_burst_resolution *= max_active_distractions
		var first_repeat_spawn := initial_burst_resolution + average_distraction_interval
		var repeat_period := EXPECTED_DISTRACTION_RESPONSE_SECONDS + average_distraction_interval
		if average_distraction_interval < EXPECTED_DISTRACTION_RESPONSE_SECONDS:
			repeat_period = EXPECTED_DISTRACTION_RESPONSE_SECONDS
		var first_repeat_completion := first_repeat_spawn + EXPECTED_DISTRACTION_RESPONSE_SECONDS
		if first_repeat_completion <= duration:
			distractions += 1 + floori(
				(duration - first_repeat_completion) / maxf(repeat_period, 0.01)
			)

	var crosswalks := 0
	var calm_zones := 0
	var event_start := 0.0
	var crosswalk_next := true
	var approach_speed := speed * 0.5
	var successful_brake_y := PLAYER_TOP_Y - CROSSWALK_IDEAL_BRAKING_DISTANCE
	var successful_crosswalk_score_time := (
		(successful_brake_y - CROSSWALK_START_Y) / approach_speed
		+ CROSSWALK_IDEAL_BRAKING_DISTANCE / (CROSSWALK_BRAKING_SPEED * 0.5)
	)
	var missed_crosswalk_score_time := (PLAYER_TOP_Y - CROSSWALK_START_Y) / approach_speed
	var expected_crosswalk_score_time := lerpf(
		missed_crosswalk_score_time,
		successful_crosswalk_score_time,
		success_rate
	)
	var successful_crosswalk_duration := (
		(successful_brake_y - CROSSWALK_START_Y) / approach_speed
		+ (CROSSWALK_END_Y - successful_brake_y) / (CROSSWALK_BRAKING_SPEED * 0.5)
	)
	var missed_crosswalk_duration := (CROSSWALK_END_Y - CROSSWALK_START_Y) / approach_speed
	var expected_crosswalk_duration := lerpf(
		missed_crosswalk_duration,
		successful_crosswalk_duration,
		success_rate
	)
	var calm_zone_entry_time := (PLAYER_TOP_Y - CALM_ZONE_INITIAL_BOTTOM_Y) / speed
	var expected_calm_zone_duration := lerpf(
		calm_zone_grace_seconds,
		calm_zone_duration_seconds,
		success_rate
	)

	# Reproduce la secuencia alternada de eventos de carretera con tiempos medios del nivel.
	# El pronóstico sólo se usa para fijar la meta antes de arrancar; nunca se actualiza en juego.
	while event_start < duration:
		if crosswalk_next:
			if event_start + expected_crosswalk_score_time <= duration:
				crosswalks += 1
			event_start += expected_crosswalk_duration + road_event_delay
		else:
			var calm_zone_score_time := calm_zone_entry_time + expected_calm_zone_duration
			if event_start + calm_zone_score_time <= duration:
				calm_zones += 1
			event_start += calm_zone_score_time + road_event_delay
		crosswalk_next = not crosswalk_next

	return {
		"distractions": distractions,
		"crosswalks": crosswalks,
		"calm_zones": calm_zones
	}

func start_run() -> void:
	if is_running:
		return
	is_running = true
	next_road_event = "crosswalk"
	road_event_active = false
	road_event_cooldown = 0.0
	distraction_elapsed = 0.0
	spawn_next_road_event()
	for index in range(max_active_distractions):
		spawn_distraction()

func stop_run() -> void:
	is_running = false
	road_event_active = false
	for event in get_children():
		event.queue_free()
	active_distractions.clear()
	occupied_distraction_slots.clear()


func _process(delta):
	if not is_running:
		return
	if not road_event_active:
		road_event_cooldown += delta

		if road_event_cooldown >= road_event_delay:
			spawn_next_road_event()

	if active_distractions.size() < max_active_distractions:
		distraction_elapsed += delta

		if distraction_elapsed >= distraction_interval:
			spawn_distraction()


func spawn_next_road_event():
	if road_event_active:
		return

	road_event_active = true
	road_event_cooldown = 0.0

	if next_road_event == "crosswalk":
		spawn_crosswalk()
		next_road_event = "calm_zone"
	else:
		spawn_calm_zone()
		next_road_event = "crosswalk"


func spawn_crosswalk():
	var crosswalk = crosswalk_scene.instantiate()
	crosswalk.configure_difficulty(difficulty_level)

	crosswalk.position = Vector2(400, -900)
	crosswalk.event_finished.connect(_on_road_event_finished)

	add_child(crosswalk)

	event_spawned.emit("crosswalk")
	print("Generado: cruce peatonal")


func spawn_calm_zone():
	var calm_zone = calm_zone_scene.instantiate()
	calm_zone.configure_difficulty(difficulty_level)

	calm_zone.position = Vector2(0, -3800)
	calm_zone.event_finished.connect(_on_road_event_finished)

	add_child(calm_zone)

	event_spawned.emit("calm_zone")
	print("Generada: zona de calma")


func _on_road_event_finished():
	road_event_active = false
	road_event_cooldown = 0.0

	print("Evento de carretera terminado")


func spawn_distraction():
	if active_distractions.size() >= max_active_distractions:
		return

	var free_slots: Array[int] = []
	for candidate_slot in range(DISTRACTION_SPAWN_POSITIONS.size()):
		if not occupied_distraction_slots.has(candidate_slot):
			free_slots.append(candidate_slot)
	if free_slots.is_empty():
		return

	var slot_index: int = free_slots.pick_random()

	var distraction = distraction_scene.instantiate()
	distraction.configure_difficulty(difficulty_level)
	distraction.side = distraction.DistractionSide.LEFT if slot_index % 2 == 0 else distraction.DistractionSide.RIGHT
	distraction.position = DISTRACTION_SPAWN_POSITIONS[slot_index]

	add_child(distraction)

	active_distractions.append(distraction)
	occupied_distraction_slots.append(slot_index)
	distraction.distraction_finished.connect(_on_distraction_finished.bind(distraction, slot_index))
	distraction.swiped_away.connect(_on_distraction_swiped)

	distraction_elapsed = 0.0
	distraction_interval = randf_range(distraction_interval_min, distraction_interval_max)

	distraction.activate()
	distraction_spawned.emit()

	print("Generada: distracción")


func _on_distraction_finished(distraction: Node2D, slot_index: int):
	active_distractions.erase(distraction)
	occupied_distraction_slots.erase(slot_index)
	distraction_elapsed = 0.0

	print("RoadEvents: distracción terminada")


func _on_distraction_swiped() -> void:
	distraction_swiped.emit()


func get_swipe_target(screen_position: Vector2) -> Node2D:
	var target: Node2D = null
	var closest_distance := INF
	for distraction in active_distractions:
		if not is_instance_valid(distraction):
			continue
		if not bool(distraction.call("can_claim_swipe_start", screen_position)):
			continue
		var distance := float(distraction.call("swipe_start_distance_squared", screen_position))
		if distance < closest_distance:
			closest_distance = distance
			target = distraction
	return target
