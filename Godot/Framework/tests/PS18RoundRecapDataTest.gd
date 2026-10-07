extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")

var _callback_host: ActivityHostType
var _round_completed_recap
var _completion_count := 0

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var host_probe := ActivityHostType.new()
	if not _require(host_probe.has_method("get_round_recap"), "Host exposes typed round recap getter"):
		host_probe.free()
		return
	host_probe.free()

	var host := ActivityHostType.new()
	root.add_child(host)
	_callback_host = host
	host.round_completed.connect(_on_round_completed)
	var config = ActivityConfigType.new()
	config.activity_id = "ps18-round-recap"
	config.player_inputs = _build_roster(3)
	var first_definition := _definition("ps18-round-one")
	var second_definition := _definition("ps18-round-two")
	var ordered_rounds: Array[MinigameDefinitionType] = [first_definition, second_definition]
	config.rounds = ordered_rounds
	config.definition = first_definition
	config.total_rounds = 2
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts the multiplayer activity"):
		return
	await process_frame

	host.get_active_connector().submit_multiplayer_result(_result(["P1", "P2", "P3"], [2, 5, 1]))
	await process_frame
	if not _require(_round_completed_recap != null, "recap is available during round_completed"):
		return
	if not _require(_completion_count == 1, "first round emits one completion event"):
		return
	if not _verify_recap(_round_completed_recap, "first callback recap", [0, 0, 0], [2, 5, 1], [2, 5, 1]):
		return

	var recap_completion_result = host.complete_round_recap()
	if not _require(recap_completion_result.success, "first round recap completes"):
		return
	var advance_result = host.advance_to_next_round()
	if not _require(advance_result.success, "Host advances to second round"):
		return
	await process_frame
	if not _require(host.get_round_recap() == null, "new round has no recap before completion"):
		return

	host.get_active_connector().submit_multiplayer_result(_result(["P1", "P2", "P3"], [3, 1, 4]))
	await process_frame
	if not _require(_completion_count == 2, "second round emits one completion event"):
		return
	if not _verify_recap(_round_completed_recap, "second callback recap", [2, 5, 1], [3, 1, 4], [5, 6, 5]):
		return

	_round_completed_recap.accumulated_before.get_total("P1").points = 90
	_round_completed_recap.round_scores.get_total("P2").points = 91
	_round_completed_recap.accumulated_after.get_total("P3").points = 92
	var fresh_recap = host.get_round_recap()
	if not _require(_verify_recap(fresh_recap, "fresh recap after mutation", [2, 5, 1], [3, 1, 4], [5, 6, 5]), "recap snapshot is isolated"):
		return
	var fresh_scores = host.get_accumulated_scores()
	if not _require(fresh_scores.get_total("P1").points == 5, "Host P1 total is isolated"):
		return
	if not _require(fresh_scores.get_total("P2").points == 6, "Host P2 total is isolated"):
		return
	if not _require(fresh_scores.get_total("P3").points == 5, "Host P3 total is isolated"):
		return

	print("PS18_ROUND_RECAP_DATA_GREEN")
	quit(0)

func _verify_recap(recap, label: String, expected_before: Array[int], expected_round: Array[int], expected_after: Array[int]) -> bool:
	if not _require(recap != null, label + " exists"):
		return false
	var previous = recap.accumulated_before
	var round_scores = recap.round_scores
	var current = recap.accumulated_after
	if not _require(previous != null and round_scores != null and current != null, label + " exposes all three score snapshots"):
		return false
	var expected_ids := ["P1", "P2", "P3"]
	if not _require(previous.get_recipient_ids() == expected_ids, label + " previous IDs match"):
		return false
	if not _require(round_scores.get_recipient_ids() == expected_ids, label + " round IDs match"):
		return false
	if not _require(current.get_recipient_ids() == expected_ids, label + " current IDs match"):
		return false
	for index in expected_ids.size():
		var player_id: String = expected_ids[index]
		if not _require(previous.get_total(player_id).points == expected_before[index], label + " previous %s matches" % player_id):
			return false
		if not _require(round_scores.get_total(player_id).points == expected_round[index], label + " round %s matches" % player_id):
			return false
		if not _require(current.get_total(player_id).points == expected_after[index], label + " current %s matches" % player_id):
			return false
	return true

func _on_round_completed(_result: MultiplayerRoundResultType) -> void:
	_completion_count += 1
	_round_completed_recap = _callback_host.get_round_recap()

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

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS18_ROUND_RECAP_FAIL: " + message)
		quit(1)
		return false
	return true
