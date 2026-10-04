extends Node2D

@onready var player = get_parent().get_node("Player")

var crosswalk_scene = preload("res://scenes/crosswalk.tscn")

var next_crosswalk_position = -1200.0

func _ready():
	spawn_crosswalk()
	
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
	
