extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const IndividualLevelResultType = preload("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")

var _cancel_count := 0
var _home_request_count := 0

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var host_probe := ActivityHostType.new()
	if not _require(host_probe.has_method("get_home_hold_control"), "Host exposes shared home control"):
		host_probe.free()
		return
	host_probe.free()

	if not await _run_multiplayer_active_cancel():
		return
	if not await _run_multiplayer_recap_cancel():
		return
	if not await _run_multiplayer_podium_persistence():
		return
	if not await _run_individual_result_persistence():
		return
	print("PS38_HOME_AVAILABLE_ACROSS_ACTIVITY_SCREENS_GREEN")
	quit(0)

func _run_multiplayer_active_cancel() -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	if not _require(host.start_activity(_multiplayer_config(1)).success, "Host starts multiplayer activity"):
		return false
	await process_frame
	var home = host.get_home_hold_control()
	if not _require(_same_bound_home(host, home), "active screen uses one Host-bound home control"):
		return false
	_cancel_count = 0
	_home_request_count = 0
	host.activity_cancelled.connect(_on_activity_cancelled)
	home.press_home()
	home.advance_hold(3.0)
	if not _require(host.is_activity_cancelled() and _cancel_count == 1, "home cancels from active multiplayer screen once"):
		return false
	return true

func _run_multiplayer_recap_cancel() -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	if not _require(host.start_activity(_multiplayer_config(2)).success, "Host starts recap activity"):
		return false
	await process_frame
	var home = host.get_home_hold_control()
	host.get_active_connector().submit_multiplayer_result(_result(["P1", "P2"], [1, 2]))
	await process_frame
	if not _require(host.get_round_recap() != null, "recap screen is available"):
		return false
	if not _require(_same_bound_home(host, home), "recap screen keeps the same Host-bound home control"):
		return false
	_cancel_count = 0
	_home_request_count = 0
	host.activity_cancelled.connect(_on_activity_cancelled)
	home.press_home()
	home.advance_hold(3.0)
	if not _require(host.is_activity_cancelled() and _cancel_count == 1, "home cancels from recap once"):
		return false
	return true

func _run_multiplayer_podium_persistence() -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	if not _require(host.start_activity(_multiplayer_config(2)).success, "Host starts podium activity"):
		return false
	await process_frame
	var home = host.get_home_hold_control()
	host.get_active_connector().submit_multiplayer_result(_result(["P1", "P2"], [3, 1]))
	await process_frame
	if not _require(host.get_round_recap() != null, "podium flow has recap before advance"):
		return false
	if not _require(host.complete_round_recap().success, "podium flow closes recap"):
		return false
	if not _require(host.advance_to_next_round().success, "podium flow advances"):
		return false
	await process_frame
	host.get_active_connector().submit_multiplayer_result(_result(["P1", "P2"], [2, 4]))
	await process_frame
	var podium = host.create_podium_view()
	if not _require(podium != null, "podium view is available"):
		return false
	root.add_child(podium)
	if not _require(_same_bound_home(host, home), "podium keeps the same Host-bound home control"):
		return false
	_cancel_count = 0
	_home_request_count = 0
	host.activity_cancelled.connect(_on_activity_cancelled)
	host.home_requested.connect(_on_home_requested)
	home.press_home()
	home.advance_hold(3.0)
	if not _require(host.is_activity_complete(), "home request preserves completed cup"):
		return false
	if not _require(not host.is_activity_cancelled() and _cancel_count == 0, "podium home does not cancel completed cup"):
		return false
	if not _require(_home_request_count == 1, "home request from podium emits once"):
		return false
	if not _require(host.get_accumulated_scores() != null and host.get_podium() != null, "podium data survives home request"):
		return false
	return true

func _run_individual_result_persistence() -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	if not _require(host.start_activity(_individual_config()).success, "Host starts individual activity"):
		return false
	await process_frame
	var home = host.get_home_hold_control()
	var result := IndividualLevelResultType.new()
	result.passed = true
	host.get_active_connector().submit_individual_result(result)
	await process_frame
	var result_view = host.create_individual_result_view()
	if not _require(result_view != null, "individual result view is available"):
		return false
	root.add_child(result_view)
	if not _require(_same_bound_home(host, home), "individual result keeps the same Host-bound home control"):
		return false
	_cancel_count = 0
	_home_request_count = 0
	host.activity_cancelled.connect(_on_activity_cancelled)
	host.home_requested.connect(_on_home_requested)
	home.press_home()
	home.advance_hold(3.0)
	if not _require(host.is_activity_complete(), "home request preserves completed individual level"):
		return false
	if not _require(not host.is_activity_cancelled() and _cancel_count == 0, "individual result home does not cancel terminal level"):
		return false
	if not _require(_home_request_count == 1, "home request from individual result emits once"):
		return false
	if not _require(host.get_individual_result() != null and host.get_individual_result().passed, "individual result survives home request"):
		return false
	return true

func _same_bound_home(host: ActivityHostType, home) -> bool:
	if home == null or not home.has_method("get_bound_host"):
		return false
	return host.get_home_hold_control() == home and home.get_bound_host() == host

func _on_activity_cancelled() -> void:
	_cancel_count += 1

func _on_home_requested() -> void:
	_home_request_count += 1

func _multiplayer_config(round_count: int) -> ActivityConfigType:
	var config := ActivityConfigType.new()
	config.activity_id = "ps38-multiplayer-%d" % round_count
	config.player_inputs = _build_roster()
	var rounds: Array[MinigameDefinitionType] = []
	for index in round_count:
		rounds.append(_definition("ps38-round-%d" % (index + 1)))
	config.rounds = rounds
	config.definition = rounds[0]
	config.total_rounds = round_count
	return config

func _individual_config() -> ActivityConfigType:
	var config := ActivityConfigType.new()
	config.activity_id = "ps38-individual"
	var player := PlayerInput.new()
	player.player_id = "SOLO"
	player.player_name = ""
	config.set_individual_roster([player])
	config.definition = _definition("ps38-individual-level")
	return config

func _definition(game_id: String) -> MinigameDefinitionType:
	var definition := MinigameDefinitionType.new()
	definition.game_id = game_id
	definition.scene = load("res://demo/PS01Consumer.tscn")
	return definition

func _result(recipient_ids: Array[String], points: Array[int]) -> MultiplayerRoundResultType:
	var result := MultiplayerRoundResultType.new()
	for index in recipient_ids.size():
		var entry := ScoreEntryType.new()
		entry.recipient_id = recipient_ids[index]
		entry.points = points[index]
		result.entries.append(entry)
	return result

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
		push_error("PS38_HOME_AVAILABLE_ACROSS_ACTIVITY_SCREENS_FAIL: " + message)
		quit(1)
		return false
	return true
