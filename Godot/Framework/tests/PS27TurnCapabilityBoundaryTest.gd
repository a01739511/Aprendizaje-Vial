extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")

var _host_turn_request_count := 0
var _connector_turn_request_count := 0

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var probe := ActivityHostType.new()
	if not _require(probe.has_signal("turn_requested"), "Host exposes turn request boundary"):
		probe.free()
		return
	probe.free()
	if not await _run_without_turns():
		return
	if not await _run_with_turns():
		return
	print("PS27_TURN_CAPABILITY_BOUNDARY_GREEN")
	quit(0)

func _run_without_turns() -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	var definition := _definition("ps27-no-turns", false)
	var config = _config("ps27-no-turns", definition)
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts non-turn activity"):
		return false
	await process_frame
	var connector = host.get_active_connector()
	if not _require(connector.has_method("request_next_turn"), "connector exposes request_next_turn"):
		return false
	var context = connector.get_round_context()
	if not _require(context.uses_turns == false, "context propagates disabled turn capability"):
		return false
	if not _require(context.active_player_id == "", "non-turn context has no active player"):
		return false
	_host_turn_request_count = 0
	_connector_turn_request_count = 0
	host.connect("turn_requested", Callable(self, "_on_host_turn_requested"))
	connector.connect("next_turn_requested", Callable(self, "_on_connector_turn_requested"))
	var request_result = connector.request_next_turn()
	if not _require(request_result == false, "connector rejects turn request when disabled"):
		return false
	if not _require(_connector_turn_request_count == 0, "disabled connector emits no turn request"):
		return false
	if not _require(_host_turn_request_count == 0, "disabled request does not reach Host"):
		return false
	return true

func _run_with_turns() -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	var definition := _definition("ps27-with-turns", true)
	var config = _config("ps27-with-turns", definition)
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts turn activity"):
		return false
	await process_frame
	var connector = host.get_active_connector()
	var context = connector.get_round_context()
	if not _require(context.uses_turns == true, "context propagates enabled turn capability"):
		return false
	if not _require(host.get_active_player_id() == "P1", "Host starts enabled turn at first roster player"):
		return false
	var original_context = context
	_host_turn_request_count = 0
	_connector_turn_request_count = 0
	host.connect("turn_requested", Callable(self, "_on_host_turn_requested"))
	connector.connect("next_turn_requested", Callable(self, "_on_connector_turn_requested"))
	var request_result = connector.request_next_turn()
	if not _require(request_result == true, "connector accepts turn request when enabled"):
		return false
	if not _require(_connector_turn_request_count == 1, "enabled connector emits one turn request"):
		return false
	if not _require(_host_turn_request_count == 1, "enabled request reaches Host"):
		return false
	if not _require(host.get_active_player_id() == "P2", "Host advances active player after request"):
		return false
	if not _require(context.active_player_id == "P1", "a previously delivered snapshot retains its original player"):
		return false
	if not _require(connector.get_round_context().active_player_id == "P2" and connector.get_round_context().game_id == original_context.game_id, "fresh snapshots expose the updated active player"):
		return false
	return true

func _on_host_turn_requested() -> void:
	_host_turn_request_count += 1

func _on_connector_turn_requested() -> void:
	_connector_turn_request_count += 1

func _definition(game_id: String, uses_turns: bool) -> MinigameDefinitionType:
	var definition := MinigameDefinitionType.new()
	definition.game_id = game_id
	definition.scene = load("res://demo/PS01Consumer.tscn")
	definition.uses_turns = uses_turns
	return definition

func _config(activity_id: String, definition: MinigameDefinitionType) -> ActivityConfigType:
	var config := ActivityConfigType.new()
	config.activity_id = activity_id
	config.definition = definition
	config.player_inputs = _build_roster()
	return config

func _build_roster() -> Array[PlayerInput]:
	var roster: Array[PlayerInput] = []
	for index in 2:
		var player := PlayerInput.new()
		player.player_id = "P%d" % (index + 1)
		player.player_name = "Player %d" % (index + 1)
		roster.append(player)
	return roster

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS27_TURN_CAPABILITY_BOUNDARY_FAIL: " + message)
		quit(1)
		return false
	return true
