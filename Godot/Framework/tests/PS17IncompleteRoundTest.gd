extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")

var _completion_count := 0
var _callback_host: ActivityHostType
var _accepted_callback_round_complete := false
var _completion_callback_round_complete := false

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var host_probe := ActivityHostType.new()
	if not _require(host_probe.has_method("is_round_complete"), "Host exposes round completion state"):
		host_probe.free()
		return
	if not _require(host_probe.has_signal("round_completed"), "Host exposes round completion signal"):
		host_probe.free()
		return
	host_probe.free()

	var host := ActivityHostType.new()
	root.add_child(host)
	var config = ActivityConfigType.new()
	config.activity_id = "ps17-incomplete-round"
	config.player_inputs = _build_roster(3)
	var first_definition := _definition("ps17-round-one")
	var second_definition := _definition("ps17-round-two")
	var ordered_rounds: Array[MinigameDefinitionType] = [first_definition, second_definition]
	config.rounds = ordered_rounds
	config.definition = first_definition
	config.total_rounds = 2
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts the multiplayer cup"):
		return
	await process_frame
	_callback_host = host
	host.multiplayer_round_result_received.connect(_on_result_received)
	host.round_completed.connect(_on_round_completed)

	var partial_result := _result(["P1"], [4])
	host.get_active_connector().submit_multiplayer_result(partial_result)
	await process_frame
	if not _require(not host.is_round_complete(), "partial result leaves round incomplete"):
		return
	if not _require(_completion_count == 0, "partial result emits no completion event"):
		return
	var scores = host.get_accumulated_scores()
	for player_id in ["P1", "P2", "P3"]:
		if not _require(scores.get_total(player_id).points == 0, "partial result leaves %s unchanged" % player_id):
			return
	var advance_result = host.advance_to_next_round()
	if not _require(not advance_result.success, "Host rejects advance before round completion"):
		return

	host.get_active_connector().submit_multiplayer_result(_result(["P1", "P2", "P3"], [4, 2, 1]))
	await process_frame
	if not _require(host.is_round_complete(), "complete result marks round complete"):
		return
	if not _require(_completion_count == 1, "complete result emits one completion event"):
		return
	if not _require(_accepted_callback_round_complete, "accepted-result callback sees completed state"):
		return
	if not _require(_completion_callback_round_complete, "completion callback sees completed state"):
		return
	scores = host.get_accumulated_scores()
	if not _require(scores.get_total("P1").points == 4, "complete result applies P1 score"):
		return
	if not _require(scores.get_total("P2").points == 2, "complete result applies P2 score"):
		return
	if not _require(scores.get_total("P3").points == 1, "complete result applies P3 score"):
		return

	print("PS17_INCOMPLETE_ROUND_GREEN")
	quit(0)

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

func _build_roster(count: int) -> Array[PlayerInput]:
	var roster: Array[PlayerInput] = []
	for index in count:
		var player := PlayerInput.new()
		player.player_id = "P%d" % (index + 1)
		player.player_name = "Player %d" % (index + 1)
		roster.append(player)
	return roster

func _on_round_completed(_result: MultiplayerRoundResultType) -> void:
	_completion_count += 1
	_completion_callback_round_complete = _callback_host.is_round_complete()

func _on_result_received(_result: MultiplayerRoundResultType) -> void:
	_accepted_callback_round_complete = _callback_host.is_round_complete()

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS17_INCOMPLETE_ROUND_FAIL: " + message)
		quit(1)
		return false
	return true
