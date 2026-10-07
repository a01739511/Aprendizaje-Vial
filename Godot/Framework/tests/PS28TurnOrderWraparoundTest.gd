extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")

var _observed_player_ids: Array[String] = []

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var probe := ActivityHostType.new()
	if not _require(probe.has_method("get_active_player_id"), "Host exposes active player ID"):
		probe.free()
		return
	probe.free()
	for player_count in [2, 3, 4]:
		if not await _run_roster(player_count):
			return
	print("PS28_TURN_ORDER_WRAPAROUND_GREEN")
	quit(0)

func _run_roster(player_count: int) -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	var definition := MinigameDefinitionType.new()
	definition.game_id = "ps28-turns-%d" % player_count
	definition.scene = load("res://demo/PS01Consumer.tscn")
	definition.uses_turns = true
	var config := ActivityConfigType.new()
	config.activity_id = "ps28-turns-%d" % player_count
	config.definition = definition
	config.player_inputs = _build_roster(player_count)
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts turn roster %d" % player_count):
		return false
	await process_frame
	var connector = host.get_active_connector()
	var context = connector.get_round_context()
	if not _require(context.uses_turns, "context enables turns for roster %d" % player_count):
		return false
	if not _require(context.active_player_id == "P1", "turn roster %d starts at P1" % player_count):
		return false
	if not _require(host.get_active_player_id() == "P1", "Host starts active player at P1 for roster %d" % player_count):
		return false
	_observed_player_ids = []
	connector.active_player_changed.connect(_on_active_player_changed)
	var expected_ids: Array[String] = []
	for step in player_count:
		var expected_id := "P%d" % ((step + 1) % player_count + 1)
		expected_ids.append(expected_id)
		if not _require(connector.request_next_turn(), "turn request %d is accepted for roster %d" % [step + 1, player_count]):
			return false
		if not _require(host.get_active_player_id() == expected_id, "Host selects %s for roster %d" % [expected_id, player_count]):
			return false
		if not _require(connector.get_active_player_id() == expected_id, "connector exposes %s for roster %d" % [expected_id, player_count]):
			return false
	if not _require(_observed_player_ids == expected_ids, "turn signal wraps for roster %d" % player_count):
		return false
	return true

func _on_active_player_changed(player_id: String) -> void:
	_observed_player_ids.append(player_id)

func _build_roster(count: int) -> Array[PlayerInput]:
	var roster: Array[PlayerInput] = []
	for index in count:
		var player := PlayerInput.new()
		player.player_id = "P%d" % (index + 1)
		player.player_name = "Player %d" % (index + 1)
		roster.append(player)
	return roster

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS28_TURN_ORDER_WRAPAROUND_FAIL: " + message)
		quit(1)
		return false
	return true
