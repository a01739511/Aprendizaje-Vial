
extends Node2D

signal event_spawned(event_type: String)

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

var next_road_event := "crosswalk"
var road_event_active := false
var road_event_cooldown := 0.0
var road_event_delay := 3.0
var distraction_interval_min := 7.0
var distraction_interval_max := 11.0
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
			road_event_delay = 3.0
		2:
			max_active_distractions = 3
			distraction_interval_min = 2.8
			distraction_interval_max = 3.4
			road_event_delay = 2.5
		3:
			max_active_distractions = 4
			distraction_interval_min = 1.9
			distraction_interval_max = 2.5
			road_event_delay = 2.0
		4:
			max_active_distractions = 5
			distraction_interval_min = 1.3
			distraction_interval_max = 1.8
			road_event_delay = 1.5
		5:
			max_active_distractions = 6
			distraction_interval_min = 0.9
			distraction_interval_max = 1.3
			road_event_delay = 1.2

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

	distraction_elapsed = 0.0
	distraction_interval = randf_range(distraction_interval_min, distraction_interval_max)

	distraction.activate()

	print("Generada: distracción")


func _on_distraction_finished(distraction: Node2D, slot_index: int):
	active_distractions.erase(distraction)
	occupied_distraction_slots.erase(slot_index)
	distraction_elapsed = 0.0

	print("RoadEvents: distracción terminada")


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
