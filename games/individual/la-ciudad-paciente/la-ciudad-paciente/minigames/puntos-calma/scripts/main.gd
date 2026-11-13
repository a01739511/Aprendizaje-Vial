extends Node2D

const MinigameConnectorType = preload("res://addons/vial_minigame_framework/connector/minigame_connector.gd")
const RoundContextType = preload("res://addons/vial_minigame_framework/core/models/round_context.gd")
const IndividualLevelResultType = preload("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")
const AudioControllerScript = preload("res://minigames/puntos-calma/scripts/audio_controller.gd")

const DESIGN_SIZE := Vector2(1280.0, 720.0)

@onready var roadside_trees = [$TreeLeft, $TreeRight, $TreeLeft2, $TreeRight2, $TreeLeft3, $TreeRight3]
@onready var roadside_buildings = [$BuildingLeft, $BuildingRight, $BuildingLeft2, $BuildingRight2, $BuildingLeft3, $BuildingRight3]
@onready var player = $Player
@onready var game_manager = $GameManager
@onready var road_events = $RoadEvents
@onready var layout_background: ColorRect = $Layout
@onready var ground: ColorRect = $Ground
@onready var lower_ground: ColorRect = $Ground2

var _connector: MinigameConnectorType
var _game_active := false
var _result_submitted := false
var _level := 1
var _audio_controller: Node
var _sidewalk_flow_marks: Array[Dictionary] = []

const SIDEWALK_MARK_COUNT := 7
const SIDEWALK_LEFT_TOP := Vector2(552.0, 366.0)
const SIDEWALK_LEFT_BOTTOM := Vector2(-1.0, 627.0)
const SIDEWALK_RIGHT_TOP := Vector2(729.0, 365.0)
const SIDEWALK_RIGHT_BOTTOM := Vector2(1281.0, 621.0)
const SIDEWALK_MARK_COLOR := Color(0.60, 0.49, 0.39, 0.76)

func _ready() -> void:
	_connector = get_node_or_null("Connector") as MinigameConnectorType
	if _connector == null:
		push_error("La Ciudad Paciente necesita un MinigameConnector.")
		return
	_audio_controller = AudioControllerScript.new()
	_audio_controller.name = "AudioController"
	add_child(_audio_controller)
	player.brake_started.connect(Callable(_audio_controller, "play_brake"))
	road_events.distraction_spawned.connect(Callable(_audio_controller, "play_distraction_pop"))
	road_events.distraction_swiped.connect(Callable(_audio_controller, "play_distraction_slide"))
	_connector.round_context_received.connect(_on_round_context_received)
	_connector.timer_expired.connect(_on_timer_expired)
	get_viewport().size_changed.connect(_update_layout)
	_update_layout()
	_create_sidewalk_flow_marks()
	set_process(false)

func _on_round_context_received(context: RoundContextType) -> void:
	_level = clampi(context.level, 1, 5)
	_result_submitted = false
	player.configure_difficulty(_level)
	road_events.configure_difficulty(_level)
	var timer_duration_seconds: float = context.timer_duration_seconds
	if timer_duration_seconds <= 0.0:
		timer_duration_seconds = 60.0
	var expected_opportunities: Dictionary = road_events.estimate_scoring_opportunities(
		timer_duration_seconds,
		player.normal_speed,
		game_manager.PASSING_SCORE_RATIO
	)
	game_manager.configure_level(_level, expected_opportunities)
	_game_active = true
	set_process(true)
	_audio_controller.call("start_round")
	road_events.start_run()

func _process(delta: float) -> void:
	if not _game_active:
		return
	# El entorno se desplaza con la velocidad del vehículo.
	var speed: float = player.speed * 0.5
	_update_sidewalk_flow_marks(speed * 0.5 * delta)

	for tree in roadside_trees:
		tree.position.y += speed * 0.5 * delta
		if tree.position.y > 730.0:
			tree.position.y -= 360.0
		var tree_depth: float = clamp((tree.position.y - 370.0) / 350.0, 0.0, 1.0)
		var side: float = -1.0 if tree.name.begins_with("TreeLeft") else 1.0
		var tree_scale: float = 0.10 + tree_depth * 0.13
		var road_half_width: float = (90.0 + tree_depth * 550.0) * 0.9444
		var sidewalk_width: float = 8.0 + tree_depth * 20.0
		var tree_radius: float = 627.0 * tree_scale
		var sidewalk_tree_gap := 12.0
		tree.position.x = 640.0 + side * (road_half_width + sidewalk_width + sidewalk_tree_gap + tree_radius)
		tree.scale = Vector2.ONE * tree_scale
		tree.offset = Vector2(0.0, -627.0)

	for building in roadside_buildings:
		building.position.y += speed * 0.5 * delta
		if building.position.y > 730.0:
			building.position.y -= 360.0
		var building_depth: float = clamp((building.position.y - 370.0) / 350.0, 0.0, 1.0)
		var side: float = -1.0 if building.name.begins_with("BuildingLeft") else 1.0
		var building_scale: float = 0.12 + building_depth * 0.26
		var road_half_width: float = (90.0 + building_depth * 550.0) * 0.9444
		var sidewalk_width: float = 8.0 + building_depth * 20.0
		var building_half_width: float = building.texture.get_width() * building_scale * 0.5
		var road_clearance := 20.0
		building.position.x = 640.0 + side * (road_half_width + sidewalk_width + building_half_width + road_clearance)
		building.scale = Vector2(building_scale, building_scale * 1.2)
		building.offset = Vector2(0.0, -building.texture.get_height() * 0.5)

func _on_timer_expired() -> void:
	_submit_individual_result()

func _submit_individual_result() -> void:
	if not _game_active or _result_submitted or _connector == null:
		return
	_game_active = false
	_result_submitted = true
	set_process(false)
	player.set_input_enabled(false)
	road_events.stop_run()
	_audio_controller.call("stop_round")
	var result := IndividualLevelResultType.new()
	result.passed = game_manager.score >= game_manager.target_score
	var receipt = _connector.submit_individual_result(result)
	if not receipt.accepted:
		push_error("El marco rechazó el resultado individual: %s" % receipt.message)

func _update_layout() -> void:
	var viewport_size: Vector2 = get_viewport_rect().size
	var horizontal_offset: float = maxf((viewport_size.x - DESIGN_SIZE.x) * 0.5, 0.0)
	var vertical_offset: float = maxf((viewport_size.y - DESIGN_SIZE.y) * 0.5, 0.0)
	position = Vector2(horizontal_offset, vertical_offset)
	layout_background.position = -position
	layout_background.size = viewport_size
	ground.offset_left = -horizontal_offset
	ground.offset_right = viewport_size.x - horizontal_offset
	lower_ground.offset_left = -horizontal_offset
	lower_ground.offset_right = viewport_size.x - horizontal_offset
	ground.offset_bottom = viewport_size.y - vertical_offset
	lower_ground.offset_bottom = viewport_size.y - vertical_offset

func _create_sidewalk_flow_marks() -> void:
	var sides := [
		{"top": SIDEWALK_LEFT_TOP, "bottom": SIDEWALK_LEFT_BOTTOM},
		{"top": SIDEWALK_RIGHT_TOP, "bottom": SIDEWALK_RIGHT_BOTTOM},
	]
	for side in sides:
		for mark_index in SIDEWALK_MARK_COUNT:
			var mark := Polygon2D.new()
			mark.color = SIDEWALK_MARK_COLOR
			mark.z_index = 2
			add_child(mark)
			var mark_y := lerpf(side.top.y + 8.0, side.bottom.y - 12.0, float(mark_index) / SIDEWALK_MARK_COUNT)
			_sidewalk_flow_marks.append({"node": mark, "top": side.top, "bottom": side.bottom, "y": mark_y})
			_update_sidewalk_flow_mark(_sidewalk_flow_marks.size() - 1)

func _update_sidewalk_flow_marks(delta_y: float) -> void:
	for mark_index in _sidewalk_flow_marks.size():
		var mark_data: Dictionary = _sidewalk_flow_marks[mark_index]
		mark_data.y += delta_y
		if mark_data.y > mark_data.bottom.y:
			mark_data.y -= mark_data.bottom.y - mark_data.top.y
		_sidewalk_flow_marks[mark_index] = mark_data
		_update_sidewalk_flow_mark(mark_index)

func _update_sidewalk_flow_mark(mark_index: int) -> void:
	var mark_data: Dictionary = _sidewalk_flow_marks[mark_index]
	var top: Vector2 = mark_data.top
	var bottom: Vector2 = mark_data.bottom
	var depth := clampf((mark_data.y - top.y) / (bottom.y - top.y), 0.0, 1.0)
	var mark_height := lerpf(10.0, 24.0, depth)
	var mark_half_width := lerpf(1.5, 4.0, depth)
	var y0: float = mark_data.y
	var y1: float = minf(y0 + mark_height, bottom.y)
	var x0 := lerpf(top.x, bottom.x, (y0 - top.y) / (bottom.y - top.y))
	var x1 := lerpf(top.x, bottom.x, (y1 - top.y) / (bottom.y - top.y))
	var mark: Polygon2D = mark_data.node
	mark.polygon = PackedVector2Array([
		Vector2(x0 - mark_half_width, y0),
		Vector2(x0 + mark_half_width, y0),
		Vector2(x1 + mark_half_width, y1),
		Vector2(x1 - mark_half_width, y1),
	])
