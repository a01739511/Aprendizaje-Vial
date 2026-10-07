extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const ActivityScoreboardType = preload("res://addons/vial_minigame_framework/core/models/activity_scoreboard.gd")
const IndividualLevelResultType = preload("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")

var _activity_completed_count := 0
var _individual_result_received_count := 0
var _individual_completed_count := 0

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	if not await _run_multiplayer_terminal_boundary():
		return
	if not await _run_individual_terminal_boundary():
		return
	print("PS37_REJECT_RESULTS_AFTER_TERMINAL_GREEN")
	quit(0)

func _run_multiplayer_terminal_boundary() -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	var config := _multiplayer_config()
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts terminal multiplayer activity"):
		return false
	await process_frame
	host.activity_completed.connect(_on_activity_completed)
	var connector = host.get_active_connector()
	var first_result := _multiplayer_result(["P1", "P2"], [3, 2])
	connector.submit_multiplayer_result(first_result)
	await process_frame
	if not _require(host.is_activity_complete(), "multiplayer activity reaches terminal state"):
		return false
	if not _require(_activity_completed_count == 1, "multiplayer completion emits once"):
		return false
	var score_snapshot: ActivityScoreboardType = host.get_accumulated_scores()
	if not _require(score_snapshot != null and score_snapshot.get_total("P1").points == 3 and score_snapshot.get_total("P2").points == 2, "multiplayer terminal score is captured"):
		return false

	connector.submit_multiplayer_result(_multiplayer_result(["P1", "P2"], [9, 9]))
	await process_frame
	var later_score_snapshot: ActivityScoreboardType = host.get_accumulated_scores()
	if not _require(later_score_snapshot != null and later_score_snapshot.get_total("P1").points == 3 and later_score_snapshot.get_total("P2").points == 2, "late multiplayer result does not alter score"):
		return false
	if not _require(_activity_completed_count == 1, "late multiplayer result does not reemit completion"):
		return false
	return true

func _run_individual_terminal_boundary() -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	var config := _individual_config()
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts terminal individual activity"):
		return false
	await process_frame
	host.individual_result_received.connect(_on_individual_result_received)
	host.individual_level_completed.connect(_on_individual_level_completed)
	var connector = host.get_active_connector()
	var first_result := IndividualLevelResultType.new()
	first_result.passed = true
	connector.submit_individual_result(first_result)
	await process_frame
	if not _require(host.is_activity_complete(), "individual activity reaches terminal state"):
		return false
	if not _require(_individual_result_received_count == 1 and _individual_completed_count == 1, "individual completion emits once"):
		return false
	var result_snapshot: IndividualLevelResultType = host.get_individual_result()
	if not _require(result_snapshot != null and result_snapshot.passed, "individual terminal result is captured"):
		return false

	var late_result := IndividualLevelResultType.new()
	late_result.passed = false
	connector.submit_individual_result(late_result)
	await process_frame
	var later_result_snapshot: IndividualLevelResultType = host.get_individual_result()
	if not _require(later_result_snapshot != null and later_result_snapshot.passed, "late individual result does not alter result"):
		return false
	if not _require(_individual_result_received_count == 1 and _individual_completed_count == 1, "late individual result does not reemit completion"):
		return false
	return true

func _on_activity_completed(_scores: ActivityScoreboardType) -> void:
	_activity_completed_count += 1

func _on_individual_result_received(_result: IndividualLevelResultType) -> void:
	_individual_result_received_count += 1

func _on_individual_level_completed(_result: IndividualLevelResultType) -> void:
	_individual_completed_count += 1

func _multiplayer_config() -> ActivityConfigType:
	var config := ActivityConfigType.new()
	config.activity_id = "ps37-multiplayer-terminal"
	config.definition = _definition("ps37-multiplayer-game")
	config.player_inputs = _build_roster()
	return config

func _individual_config() -> ActivityConfigType:
	var config := ActivityConfigType.new()
	config.activity_id = "ps37-individual-terminal"
	var player := PlayerInput.new()
	player.player_id = "SOLO"
	player.player_name = ""
	config.set_individual_roster([player])
	config.definition = _definition("ps37-individual-game")
	return config

func _definition(game_id: String) -> MinigameDefinitionType:
	var definition := MinigameDefinitionType.new()
	definition.game_id = game_id
	definition.scene = load("res://demo/PS01Consumer.tscn")
	return definition

func _multiplayer_result(recipient_ids: Array[String], points: Array[int]) -> MultiplayerRoundResultType:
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
		push_error("PS37_REJECT_RESULTS_AFTER_TERMINAL_FAIL: " + message)
		quit(1)
		return false
	return true
