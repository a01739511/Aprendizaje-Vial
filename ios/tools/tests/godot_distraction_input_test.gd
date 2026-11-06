extends SceneTree

const DistractionScript = preload("res://minigames/puntos-calma/scripts/distraction.gd")
const SPAWN_POSITIONS := [
	Vector2(90.0, 150.0),
	Vector2(970.0, 150.0),
	Vector2(220.0, 290.0),
	Vector2(840.0, 290.0),
	Vector2(90.0, 430.0),
	Vector2(970.0, 430.0)
]

class TestGameManager extends Node:
	var removed_count := 0
	var ignored_count := 0

	func register_distraction(_response_seconds: float) -> void:
		removed_count += 1

	func register_ignored_distraction() -> void:
		ignored_count += 1

class TestRoadEvents extends Node2D:
	var active_distractions: Array[Node2D] = []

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

var _game_manager: TestGameManager
var _road_events: TestRoadEvents

func _initialize() -> void:
	call_deferred("_run_tests")

func _run_tests() -> void:
	var game_root := Node2D.new()
	game_root.name = "GameRoot"
	root.add_child(game_root)
	_game_manager = TestGameManager.new()
	_game_manager.name = "GameManager"
	game_root.add_child(_game_manager)
	_road_events = TestRoadEvents.new()
	_road_events.name = "RoadEvents"
	game_root.add_child(_road_events)
	await process_frame

	var successful_swipes := 0
	for repetition in range(12):
		var distractions: Array[Node2D] = []
		for index in range(SPAWN_POSITIONS.size()):
			distractions.append(_spawn_distraction(index))
		await process_frame
		_assert(_road_events.active_distractions.size() == 6, "all six accumulated distractions are available")

		# Two fingers must never dismiss two accumulated distractions at once.
		var first := distractions[0]
		var second := distractions[1]
		var first_start := _center(first)
		var second_start := _center(second)
		_send_touch(first_start, true, 11)
		_send_touch(second_start, true, 22)
		_send_drag(second_start + Vector2(130.0, 0.0), 22)
		_send_touch(second_start + Vector2(130.0, 0.0), false, 22)
		_assert(_game_manager.removed_count == repetition * 6, "a second finger cannot clear another card")
		_send_drag(first_start + Vector2(130.0, 0.0), 11)
		_send_touch(first_start + Vector2(130.0, 0.0), false, 11)
		_assert(_game_manager.removed_count == repetition * 6, "wrong direction releases the swipe lock without clearing a card")
		_send_touch(first_start, true, 33)
		_send_drag(first_start + _direction(first), 33)
		_send_touch(first_start + _direction(first), false, 33)
		await process_frame
		_assert(_game_manager.removed_count == repetition * 6 + 1, "the captured finger clears exactly one card")
		successful_swipes += 1

		for index in range(1, distractions.size()):
			var distraction := distractions[index]
			var start := _center(distraction)
			if (repetition + index) % 2 == 0:
				_send_touch(start, true, 100 + index)
				_send_drag(start + _direction(distraction), 100 + index)
				_send_touch(start + _direction(distraction), false, 100 + index)
			else:
				_send_mouse(start, true)
				_send_mouse_motion(start + _direction(distraction))
				_send_mouse(start + _direction(distraction), false)
			await process_frame
			_assert(
				_game_manager.removed_count == repetition * 6 + index + 1,
				"each drag clears one notification, sequentially"
			)
			successful_swipes += 1

		_assert(_road_events.active_distractions.is_empty(), "the full six-notification queue can be cleared")

	_assert(successful_swipes == 72, "72 sequential swipes completed")
	_assert(_game_manager.ignored_count == 0, "successful drags do not count as ignored distractions")
	print("PASS: 72 sequential distraction swipes, including multi-touch capture and mouse/touch input")
	quit(0)

func _spawn_distraction(index: int) -> Node2D:
	var distraction := Node2D.new()
	distraction.name = "Distraction%d" % index
	distraction.set_script(DistractionScript)
	distraction.position = SPAWN_POSITIONS[index]
	distraction.set("side", 0 if index % 2 == 0 else 1)
	for child_name in ["Distraccion1", "Distraccion2"]:
		var sprite := Sprite2D.new()
		sprite.name = child_name
		distraction.add_child(sprite)
	for child_name in ["HintLeft", "HintRight"]:
		var hint := Label.new()
		hint.name = child_name
		distraction.add_child(hint)
	_road_events.add_child(distraction)
	_road_events.active_distractions.append(distraction)
	distraction.connect("distraction_finished", Callable(self, "_on_distraction_finished").bind(distraction))
	distraction.call("activate")
	return distraction

func _on_distraction_finished(distraction: Node2D) -> void:
	_road_events.active_distractions.erase(distraction)

func _center(distraction: Node2D) -> Vector2:
	return distraction.get_global_transform_with_canvas() * Vector2(100.0, 75.0)

func _direction(distraction: Node2D) -> Vector2:
	return Vector2(130.0 if int(distraction.get("side")) == 1 else -130.0, 0.0)

func _send_touch(position: Vector2, pressed: bool, index: int) -> void:
	var event := InputEventScreenTouch.new()
	event.position = position
	event.pressed = pressed
	event.index = index
	Input.parse_input_event(event)

func _send_drag(position: Vector2, index: int) -> void:
	var event := InputEventScreenDrag.new()
	event.position = position
	event.index = index
	Input.parse_input_event(event)

func _send_mouse(position: Vector2, pressed: bool) -> void:
	var event := InputEventMouseButton.new()
	event.position = position
	event.button_index = MOUSE_BUTTON_LEFT
	event.pressed = pressed
	Input.parse_input_event(event)

func _send_mouse_motion(position: Vector2) -> void:
	var event := InputEventMouseMotion.new()
	event.position = position
	Input.parse_input_event(event)

func _assert(condition: bool, message: String) -> void:
	if not condition:
		push_error("FAIL: " + message)
		quit(1)
