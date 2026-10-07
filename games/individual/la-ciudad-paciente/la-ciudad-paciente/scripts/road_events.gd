extends Node2D

@onready var player = get_parent().get_node("Player")

var crosswalk_scene = preload("res://scenes/crosswalk.tscn")
var next_crosswalk_position = -1200.0

var distraction_scene = preload("res://scenes/distraction.tscn")
var active_distraction = null

func _ready():
	spawn_crosswalk()
	spawn_distraction(0)

# Recorre los hijos de RoadEvents y devuelve un crosswalk
func get_active_crosswalk():
	for event in get_children():
		if event is ColorRect:
			return event

	return null
	
func spawn_crosswalk():
	var crosswalk = crosswalk_scene.instantiate()
	
	crosswalk.position = Vector2(400, next_crosswalk_position)
	
	add_child(crosswalk)
	
	next_crosswalk_position -= 1000
	
func spawn_distraction(side):
	var distraction = distraction_scene.instantiate()
	
	distraction.side = side
	
	if side == distraction.DistractionSide.LEFT:
		distraction.position = Vector2(50, 330)
	else:
		distraction.position = Vector2(850, 330)
	
	add_child(distraction)
	
	# Le dice a road events que esta es la distracción que puede interactar
	active_distraction = distraction
	distraction.distraction_finished.connect(_on_distraction_finished)
	distraction.activate()

func _on_distraction_finished():
	active_distraction = null
	
	print("RoadEvents: distracción terminada")
