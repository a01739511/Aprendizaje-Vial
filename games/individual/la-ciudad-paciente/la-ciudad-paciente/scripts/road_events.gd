
extends Node2D

signal event_spawned(event_type: String)

@onready var player = get_parent().get_node("Player")

var crosswalk_scene = preload("res://scenes/crosswalk.tscn")
var calm_zone_scene = preload("res://scenes/calm_zone.tscn")
var distraction_scene = preload("res://scenes/distraction.tscn")

var next_road_event := "crosswalk"
var road_event_active := false
var road_event_cooldown := 0.0
var road_event_delay := 3.0

var distraction_elapsed := 0.0
var distraction_interval := 8.0
var active_distraction = null


func _ready():
	randomize()
	spawn_next_road_event()
	spawn_distraction()


func _process(delta):
	if not road_event_active:
		road_event_cooldown += delta

		if road_event_cooldown >= road_event_delay:
			spawn_next_road_event()

	if active_distraction == null:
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

	crosswalk.position = Vector2(400, -900)
	crosswalk.event_finished.connect(_on_road_event_finished)

	add_child(crosswalk)

	event_spawned.emit("crosswalk")
	print("Generado: cruce peatonal")


func spawn_calm_zone():
	var calm_zone = calm_zone_scene.instantiate()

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
	if active_distraction != null:
		return

	var distraction = distraction_scene.instantiate()

	distraction.side = randi_range(0, 1)

	if distraction.side == distraction.DistractionSide.LEFT:
		distraction.position = Vector2(250, 300)
	else:
		distraction.position = Vector2(850, 300)

	add_child(distraction)

	active_distraction = distraction
	distraction.distraction_finished.connect(_on_distraction_finished)

	distraction_elapsed = 0.0
	distraction_interval = randf_range(7.0, 11.0)

	distraction.activate()

	print("Generada: distracción")


func _on_distraction_finished():
	active_distraction = null
	distraction_elapsed = 0.0

	print("RoadEvents: distracción terminada")
