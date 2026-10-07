extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const ActivityScoreboardType = preload("res://addons/vial_minigame_framework/core/models/activity_scoreboard.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")

var _callback_host: ActivityHostType
var _activity_completion_count := 0
var _final_scores: ActivityScoreboardType

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var host_probe := ActivityHostType.new()
	if not _require(host_probe.has_method("is_activity_complete"), "Host exposes activity completion state"):
		host_probe.free()
		return
	if not _require(host_probe.has_signal("activity_completed"), "Host exposes typed activity completion signal"):
		host_probe.free()
		return
	host_probe.free()

	var host := ActivityHostType.new()
	root.add_child(host)
	_callback_host = host
	host.activity_completed.connect(_on_activity_completed)
	var config = ActivityConfigType.new()
	config.activity_id = "ps20-cup-complete"
	config.player_inputs = _build_roster()
	var first_definition := _definition("ps20-round-one")
	var second_definition := _definition("ps20-round-two")
	var ordered_rounds: Array[MinigameDefinitionType] = [first_definition, second_definition]
	config.rounds = ordered_rounds
	config.definition = first_definition
	config.total_rounds = 2
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts the cup"):
		return
	await process_frame

	host.get_active_connector().submit_multiplayer_result(_result(["P1", "P2"], [2, 3]))
	await process_frame
	if not _require(not host.is_activity_complete(), "first round does not complete the cup"):
		return
	if not _require(_activity_completion_count == 0, "first round emits no activity completion"):
		return
	var first_recap_completion = host.complete_round_recap()
	if not _require(first_recap_completion.success, "first round recap completes"):
		return
	var advance_result = host.advance_to_next_round()
	if not _require(advance_result.success, "Host loads the second round"):
		return
	await process_frame
	if not _require(not host.is_activity_complete(), "second round starts before cup completion"):
		return

	host.get_active_connector().submit_multiplayer_result(_result(["P1"], [7]))
	await process_frame
	if not _require(not host.is_activity_complete(), "partial final result does not complete the cup"):
		return
	if not _require(_activity_completion_count == 0, "partial final result emits no activity completion"):
		return
	var scores_after_partial = host.get_accumulated_scores()
	if not _require(scores_after_partial.get_total("P1").points == 2, "partial final result leaves P1 total unchanged"):
		return
	if not _require(scores_after_partial.get_total("P2").points == 3, "partial final result leaves P2 total unchanged"):
		return

	host.get_active_connector().submit_multiplayer_result(_result(["P1", "P2"], [4, 1]))
	await process_frame
	if not _require(host.is_activity_complete(), "complete final result completes the cup"):
		return
	if not _require(_activity_completion_count == 1, "cup completion emits once"):
		return
	if not _require(_final_scores != null, "completion signal provides final snapshot"):
		return
	if not _require(_final_scores.get_total("P1").points == 6, "final snapshot keeps P1 total"):
		return
	if not _require(_final_scores.get_total("P2").points == 4, "final snapshot keeps P2 total"):
		return
	var final_scores = host.get_accumulated_scores()
	if not _require(final_scores.get_total("P1").points == 6, "Host exposes final P1 total"):
		return
	if not _require(final_scores.get_total("P2").points == 4, "Host exposes final P2 total"):
		return

	var blocked_advance = host.advance_to_next_round()
	if not _require(not blocked_advance.success, "Host rejects advance after cup completion"):
		return
	host.get_active_connector().submit_multiplayer_result(_result(["P1", "P2"], [9, 9]))
	await process_frame
	if not _require(_activity_completion_count == 1, "duplicate final result does not complete cup twice"):
		return

	print("PS20_CUP_COMPLETES_AFTER_ALL_ROUNDS_GREEN")
	quit(0)

func _on_activity_completed(final_scores: ActivityScoreboardType) -> void:
	_activity_completion_count += 1
	_final_scores = final_scores
	if not _callback_host.is_activity_complete():
		push_error("PS20_CUP_COMPLETES_AFTER_ALL_ROUNDS_FAIL: completion callback sees incomplete activity")
		quit(1)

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
		push_error("PS20_CUP_COMPLETES_AFTER_ALL_ROUNDS_FAIL: " + message)
		quit(1)
		return false
	return true
