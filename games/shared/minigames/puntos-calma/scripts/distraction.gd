extends Node2D

signal distraction_finished
signal swiped_away

enum DistractionSide {
	LEFT,
	RIGHT
}

@export var side =  DistractionSide.LEFT
@onready var game_root: Node = get_parent().get_parent()
@onready var game_manager = game_root.get_node("GameManager")
@onready var left_visual: Sprite2D = $Distraccion1
@onready var right_visual: Sprite2D = $Distraccion2
@onready var left_hint: Label = $HintLeft
@onready var right_hint: Label = $HintRight

var is_active = false

# Dónde comenzó el dedo/mouse
var swipe_start := Vector2.ZERO
var swiping := false
var swipe_threshold := 80.0

# Movimiento de la distracción
var movement_time := 0.0
var movement_speed := 2.0
var movement_distance := 30.0
var initial_x := 0.0

# Para el tiempo y cálculo del puntaje
var distraction_time := 0.0
var max_time := 7.0

func configure_difficulty(level: int) -> void:
	match clampi(level, 1, 5):
		1:
			max_time = 7.0
			movement_speed = 2.0
		2:
			max_time = 4.8
			movement_speed = 2.6
		3:
			max_time = 4.2
			movement_speed = 2.9
		4:
			max_time = 3.6
			movement_speed = 3.2
		5:
			max_time = 3.0
			movement_speed = 3.5

func _ready():
	initial_x = position.x
	left_visual.visible = side == DistractionSide.LEFT
	right_visual.visible = side == DistractionSide.RIGHT
	left_hint.visible = side == DistractionSide.LEFT
	right_hint.visible = side == DistractionSide.RIGHT

func _process(delta):
	movement_time += delta
	distraction_time += delta

	position.x = initial_x + sin(movement_time * movement_speed) * movement_distance

	if distraction_time >= max_time:
		ignore_distraction()

func _input(event):
	if not is_active:
		return

	if event is InputEventMouseButton:
		if event.button_index == MOUSE_BUTTON_LEFT:
			if event.pressed:
				swipe_start = event.position
				swiping = true
			else:
				if swiping:
					check_swipe(event.position)

					swiping = false

	elif event is InputEventScreenTouch:
		if event.pressed:
			swipe_start = event.position
			swiping = true
		else:
			if swiping:
				check_swipe(event.position)

				swiping = false


func check_swipe(end_position: Vector2):
	# cuando se suelta se calcula donde terminó el swipe
	var swipe_distance = end_position.x - swipe_start.x

	if abs(swipe_distance) < swipe_threshold:
		return

	if swipe_distance > 0:
		print("Swipe hacia la derecha")

		if side == DistractionSide.RIGHT:
			get_viewport().set_input_as_handled()
			remove_distraction()
		else:
			print("Swipe incorrecto")

	else:
		print("Swipe hacia la izquierda")

		if side == DistractionSide.LEFT:
			get_viewport().set_input_as_handled()
			remove_distraction()
		else:
			print("Swipe incorrecto")

func remove_distraction():
	print("Distracción eliminada correctamente")
	game_manager.register_distraction(distraction_time)
	swiped_away.emit()
	distraction_finished.emit()
	queue_free()

func ignore_distraction():
	print("Distracción ignorada")
	game_manager.break_calm_streak()
	distraction_finished.emit()
	queue_free()

func activate():
	is_active = true

func deactivate():
	is_active = false
