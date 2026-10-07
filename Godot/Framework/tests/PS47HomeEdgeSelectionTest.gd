extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")

const VIEWPORT_SIZE := Vector2(1280.0, 800.0)
const SAFE_INSETS := Rect2(32.0, 18.0, 28.0, 12.0)
const HOME_SIZE := Vector2(144.0, 144.0)
const HOME_CLEARANCE := 160.0

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	for edge in [
		MinigameDefinitionType.HomeEdge.TOP,
		MinigameDefinitionType.HomeEdge.RIGHT,
		MinigameDefinitionType.HomeEdge.BOTTOM,
		MinigameDefinitionType.HomeEdge.LEFT,
	]:
		if not await _run_edge(edge):
			return
	print("PS47_HOME_EDGE_SELECTION_GREEN")
	quit(0)

func _run_edge(edge: int) -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	var config := _config(edge)
	if not _require(host.start_activity(config).success, "Host starts activity for edge %d" % edge):
		return false
	if not _require(host.get_home_edge() == edge, "Host resolves selected edge %d" % edge):
		return false
	await process_frame
	var shell = load("res://addons/vial_minigame_framework/ui/multiplayer_shell.tscn").instantiate()
	root.add_child(shell)
	shell.bind_to_host(host)
	var frame = shell.refresh_layout(VIEWPORT_SIZE, SAFE_INSETS)
	await process_frame
	var home = host.get_home_hold_control()
	var expected_home := _expected_home_rect(edge, frame.safe_rect)
	if not _require(_rect_near(home.get_global_rect(), expected_home), "Home is centered on edge %d" % edge):
		return false
	var expected_region := _expected_game_region(edge, frame.safe_rect)
	if not _require(_rect_near(shell.get_game_region_rect(), expected_region), "Playfield reserves edge %d for Home" % edge):
		return false
	if not _require(not shell.get_game_region_rect().intersects(home.get_global_rect()), "playfield never overlaps Home at edge %d" % edge):
		return false
	shell.queue_free()
	host.queue_free()
	await process_frame
	return true

func _expected_home_rect(edge: int, safe_rect: Rect2) -> Rect2:
	match edge:
		MinigameDefinitionType.HomeEdge.RIGHT:
			return Rect2(Vector2(safe_rect.end.x - HOME_SIZE.x, safe_rect.position.y + (safe_rect.size.y - HOME_SIZE.y) * 0.5), HOME_SIZE)
		MinigameDefinitionType.HomeEdge.BOTTOM:
			return Rect2(Vector2(safe_rect.position.x + (safe_rect.size.x - HOME_SIZE.x) * 0.5, safe_rect.end.y - HOME_SIZE.y), HOME_SIZE)
		MinigameDefinitionType.HomeEdge.LEFT:
			return Rect2(Vector2(safe_rect.position.x, safe_rect.position.y + (safe_rect.size.y - HOME_SIZE.y) * 0.5), HOME_SIZE)
		_:
			return Rect2(Vector2(safe_rect.position.x + (safe_rect.size.x - HOME_SIZE.x) * 0.5, safe_rect.position.y), HOME_SIZE)

func _expected_game_region(edge: int, safe_rect: Rect2) -> Rect2:
	match edge:
		MinigameDefinitionType.HomeEdge.RIGHT:
			return Rect2(safe_rect.position, Vector2(safe_rect.size.x - HOME_CLEARANCE, safe_rect.size.y))
		MinigameDefinitionType.HomeEdge.BOTTOM:
			return Rect2(safe_rect.position, Vector2(safe_rect.size.x, safe_rect.size.y - HOME_CLEARANCE))
		MinigameDefinitionType.HomeEdge.LEFT:
			return Rect2(safe_rect.position + Vector2(HOME_CLEARANCE, 0.0), Vector2(safe_rect.size.x - HOME_CLEARANCE, safe_rect.size.y))
		_:
			return Rect2(safe_rect.position + Vector2(0.0, HOME_CLEARANCE), Vector2(safe_rect.size.x, safe_rect.size.y - HOME_CLEARANCE))

func _config(edge: int) -> ActivityConfigType:
	var definition := MinigameDefinitionType.new()
	definition.game_id = "ps47-home-edge-%d" % edge
	definition.scene = load("res://demo/PS01Consumer.tscn")
	if edge != MinigameDefinitionType.HomeEdge.TOP:
		definition.home_edge = edge
	var config := ActivityConfigType.new()
	config.activity_id = "ps47-home-edge-%d" % edge
	config.definition = definition
	for index in 2:
		var player := PlayerInput.new()
		player.player_id = "P%d" % (index + 1)
		player.player_name = "Player %d" % (index + 1)
		config.player_inputs.append(player)
	return config

func _rect_near(actual: Rect2, expected: Rect2, tolerance: float = 0.01) -> bool:
	return absf(actual.position.x - expected.position.x) <= tolerance and absf(actual.position.y - expected.position.y) <= tolerance and absf(actual.size.x - expected.size.x) <= tolerance and absf(actual.size.y - expected.size.y) <= tolerance

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS47_HOME_EDGE_SELECTION_FAIL: " + message)
		quit(1)
		return false
	return true
