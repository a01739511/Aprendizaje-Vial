extends Node2D

signal distraction_finished
signal swiped_away

enum DistractionSide {
	LEFT,
	RIGHT
}

@export var side = DistractionSide.LEFT
@onready var game_root: Node = get_parent().get_parent()
@onready var game_manager = game_root.get_node("GameManager")
@onready var left_visual: Sprite2D = $Distraccion1
@onready var right_visual: Sprite2D = $Distraccion2
@onready var left_hint: Label = $HintLeft
@onready var right_hint: Label = $HintRight

const SWIPE_INPUT_NONE := 0
const SWIPE_INPUT_TOUCH := 1
const SWIPE_INPUT_MOUSE := 2
const SWIPE_HIT_AREA := Rect2(-30.0, -10.0, 260.0, 180.0)
const SWIPE_TARGET_CENTER := Vector2(100.0, 75.0)

# One lock across every distraction guarantees that a multi-touch gesture can
# dismiss only one notification at a time.
static var _swipe_owner: WeakRef

var is_active := false
var swiping := false
var swipe_start := Vector2.ZERO
var swipe_threshold := 80.0
var _swipe_input_kind := SWIPE_INPUT_NONE
var _swipe_pointer_id := -1
var _dismissed := false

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

func _ready() -> void:
	initial_x = position.x
	left_visual.visible = side == DistractionSide.LEFT
	right_visual.visible = side == DistractionSide.RIGHT
	left_hint.visible = side == DistractionSide.LEFT
	right_hint.visible = side == DistractionSide.RIGHT

func _process(delta: float) -> void:
	if _dismissed:
		return
	movement_time += delta
	distraction_time += delta

	position.x = initial_x + sin(movement_time * movement_speed) * movement_distance

	if distraction_time >= max_time:
		ignore_distraction()

func _input(event: InputEvent) -> void:
	if not is_active or _dismissed:
		return

	if event is InputEventScreenTouch:
		if event.pressed:
			_begin_swipe_if_targeted(event.position, SWIPE_INPUT_TOUCH, event.index)
		elif _matches_swipe(SWIPE_INPUT_TOUCH, event.index):
			_try_complete_swipe(event.position)
			_end_swipe()
	elif event is InputEventScreenDrag:
		if _matches_swipe(SWIPE_INPUT_TOUCH, event.index):
			# Complete as soon as the finger crosses the threshold; this does not
			# depend on iOS delivering a perfectly positioned touch-up event.
			_try_complete_swipe(event.position)
	elif event is InputEventMouseButton and event.button_index == MOUSE_BUTTON_LEFT:
		if event.pressed:
			_begin_swipe_if_targeted(event.position, SWIPE_INPUT_MOUSE, -1)
		elif _matches_swipe(SWIPE_INPUT_MOUSE, -1):
			_try_complete_swipe(event.position)
			_end_swipe()
	elif event is InputEventMouseMotion and _matches_swipe(SWIPE_INPUT_MOUSE, -1):
		_try_complete_swipe(event.position)

func _begin_swipe_if_targeted(
	screen_position: Vector2,
	input_kind: int,
	pointer_id: int
) -> void:
	if swiping or _has_other_swipe_owner():
		return
	if not _is_swipe_target(screen_position):
		return

	swiping = true
	_swipe_input_kind = input_kind
	_swipe_pointer_id = pointer_id
	swipe_start = screen_position
	_swipe_owner = weakref(self)
	get_viewport().set_input_as_handled()

func _is_swipe_target(screen_position: Vector2) -> bool:
	var road_events := get_parent()
	if road_events == null or not road_events.has_method("get_swipe_target"):
		return false
	return road_events.call("get_swipe_target", screen_position) == self

func _has_other_swipe_owner() -> bool:
	if _swipe_owner == null:
		return false
	var owner := _swipe_owner.get_ref() as Node
	return is_instance_valid(owner) and owner != self

func _matches_swipe(input_kind: int, pointer_id: int) -> bool:
	return (
		swiping
		and _swipe_input_kind == input_kind
		and _swipe_pointer_id == pointer_id
		and _get_swipe_owner() == self
	)

func _get_swipe_owner() -> Node:
	if _swipe_owner == null:
		return null
	return _swipe_owner.get_ref() as Node

func can_claim_swipe_start(screen_position: Vector2) -> bool:
	var local_position := get_global_transform_with_canvas().affine_inverse() * screen_position
	return SWIPE_HIT_AREA.has_point(local_position)

func swipe_start_distance_squared(screen_position: Vector2) -> float:
	var local_position := get_global_transform_with_canvas().affine_inverse() * screen_position
	return local_position.distance_squared_to(SWIPE_TARGET_CENTER)

func _try_complete_swipe(end_position: Vector2) -> void:
	if not swiping or _dismissed:
		return
	var swipe_distance := end_position.x - swipe_start.x
	if absf(swipe_distance) < swipe_threshold:
		return

	var correct_direction := (
		(side == DistractionSide.RIGHT and swipe_distance > 0.0)
		or (side == DistractionSide.LEFT and swipe_distance < 0.0)
	)
	if not correct_direction:
		return

	get_viewport().set_input_as_handled()
	_end_swipe()
	remove_distraction()

func _end_swipe() -> void:
	swiping = false
	_swipe_input_kind = SWIPE_INPUT_NONE
	_swipe_pointer_id = -1
	if _get_swipe_owner() == self:
		_swipe_owner = null

func remove_distraction() -> void:
	if _dismissed:
		return
	_dismissed = true
	is_active = false
	_end_swipe()
	print("Distracción eliminada correctamente")
	game_manager.register_distraction(distraction_time)
	swiped_away.emit()
	distraction_finished.emit()
	queue_free()

func ignore_distraction() -> void:
	if _dismissed:
		return
	_dismissed = true
	is_active = false
	_end_swipe()
	print("Distracción ignorada")
	game_manager.register_ignored_distraction()
	distraction_finished.emit()
	queue_free()

func activate() -> void:
	if _dismissed:
		return
	is_active = true

func deactivate() -> void:
	is_active = false
	_end_swipe()
