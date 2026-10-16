extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")

var _turn_request_count := 0
var _active_player_change_count := 0
var _cancel_count := 0

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	if not await _run_normal_turn():
		return
	if not await _run_after_completed_round():
		return
	if not await _run_after_cancel():
		return
	print("PS29_TURN_REQUESTS_TERMINAL_BOUNDARY_GREEN")
	quit(0)

func _run_normal_turn() -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	var config := _config("ps29-normal", 3)
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts active turn activity"):
		return false
	await process_frame
	var connector = host.get_active_connector()
	_connect_turn_observers(host, connector)
	if not _require(connector.request_next_turn(), "active turn request is accepted"):
		return false
	if not _require(host.get_active_player_id() == "P2", "active turn rotates to P2"):
		return false
	if not _require(_turn_request_count == 1 and _active_player_change_count == 1, "active turn emits normal notifications"):
		return false
	return true

func _run_after_completed_round() -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	var config := _config("ps29-completed", 2)
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts completion boundary activity"):
		return false
	await process_frame
	var connector = host.get_active_connector()
	_connect_turn_observers(host, connector)
	host.get_active_connector().submit_multiplayer_result(_result(["P1", "P2"], [4, 3]))
	await process_frame
	var active_before_request := host.get_active_player_id()
	_turn_request_count = 0
	_active_player_change_count = 0
	if not _require(host.is_round_complete(), "round is terminal before turn request"):
		return false
	if not _require(not connector.request_next_turn(), "connector rejects a post-result request"):
		return false
	if not _require(host.get_active_player_id() == active_before_request, "completed round keeps active player"):
		return false
	if not _require(_turn_request_count == 0 and _active_player_change_count == 0, "completed round emits no turn notifications"):
		return false
	return true

func _run_after_cancel() -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	var config := _config("ps29-cancelled", 3)
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts cancellation boundary activity"):
		return false
	await process_frame
	var connector = host.get_active_connector()
	_connect_turn_observers(host, connector)
	host.connect("activity_cancelled", Callable(self, "_on_activity_cancelled"))
	var active_before_cancel := host.get_active_player_id()
	var cancel_result = host.call("cancel_activity")
	if not _require(cancel_result.success, "Host exposes successful cancellation boundary"):
		return false
	if not _require(host.is_activity_cancelled(), "Host marks activity cancelled"):
		return false
	if not _require(_cancel_count == 1, "Host emits cancellation once"):
		return false
	_turn_request_count = 0
	_active_player_change_count = 0
	if not _require(not connector.request_next_turn(), "connector rejects a post-cancel request"):
		return false
	if not _require(host.get_active_player_id() == active_before_cancel, "cancelled activity keeps active player"):
		return false
	if not _require(_turn_request_count == 0 and _active_player_change_count == 0, "cancelled activity emits no turn notifications"):
		return false
	return true

func _connect_turn_observers(host: ActivityHostType, connector) -> void:
	_turn_request_count = 0
	_active_player_change_count = 0
	host.connect("turn_requested", Callable(self, "_on_turn_requested"))
	connector.active_player_changed.connect(_on_active_player_changed)

func _on_turn_requested() -> void:
	_turn_request_count += 1

func _on_active_player_changed(_player_id: String) -> void:
	_active_player_change_count += 1

func _on_activity_cancelled() -> void:
	_cancel_count += 1

func _config(activity_id: String, player_count: int) -> ActivityConfigType:
	var config := ActivityConfigType.new()
	config.activity_id = activity_id
	config.definition = _definition(activity_id + "-game")
	config.player_inputs = _build_roster(player_count)
	return config

func _definition(game_id: String) -> MinigameDefinitionType:
	var definition := MinigameDefinitionType.new()
	definition.game_id = game_id
	definition.scene = load("res://demo/PS01Consumer.tscn")
	definition.uses_turns = true
	return definition

func _result(recipient_ids: Array[String], points: Array[int]) -> MultiplayerRoundResultType:
	var result := MultiplayerRoundResultType.new()
	for index in recipient_ids.size():
		var entry := ScoreEntryType.new()
		entry.recipient_id = recipient_ids[index]
		entry.points = points[index]
		result.entries.append(entry)
	return result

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
		push_error("PS29_TURN_REQUESTS_TERMINAL_BOUNDARY_FAIL: " + message)
		quit(1)
		return false
	return true
