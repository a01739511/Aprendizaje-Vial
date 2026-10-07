extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")

var _cancel_count := 0

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var host := ActivityHostType.new()
	root.add_child(host)
	host.activity_cancelled.connect(_on_activity_cancelled)
	var config := _config()
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts three-round cup"):
		return
	await process_frame

	host.get_active_connector().submit_multiplayer_result(_result(["P1", "P2"], [2, 1]))
	await process_frame
	if not _require(host.get_accumulated_scores().get_total("P1").points == 2, "first round updates accumulated P1 score"):
		return
	if not _require(host.get_current_round_scores().get_total("P1").points == 2, "first round updates local P1 score"):
		return
	if not _require(host.get_round_recap() != null, "first round creates recap"):
		return
	if not _require(host.complete_round_recap().success, "first round recap closes"):
		return
	if not _require(host.advance_to_next_round().success, "Host advances to second round"):
		return
	await process_frame

	# A valid positive second round keeps the third round pending.
	host.get_active_connector().submit_multiplayer_result(_result(["P1", "P2"], [4, 3]))
	await process_frame
	if not _require(not host.is_activity_complete(), "second round does not complete three-round cup"):
		return
	if not _require(host.get_accumulated_scores().get_total("P1").points == 6, "second round adds to accumulated P1 score"):
		return
	if not _require(host.get_current_round_scores().get_total("P1").points == 4, "second round local P1 score is positive"):
		return
	if not _require(host.get_current_round_scores().get_total("P2").points == 3, "second round local P2 score is positive"):
		return
	if not _require(host.get_round_recap() != null, "second round creates recap"):
		return

	var cancel_result = host.cancel_activity()
	if not _require(cancel_result.success, "Host cancels active cup"):
		return
	if not _require(host.is_activity_cancelled(), "Host marks cup cancelled"):
		return
	if not _require(_cancel_count == 1, "cancellation emits once"):
		return
	if not _require(host.get_accumulated_scores() == null, "cancellation discards accumulated cup scores"):
		return
	if not _require(host.get_current_round_scores() == null, "cancellation discards current round scores"):
		return
	if not _require(host.get_round_recap() == null, "cancellation discards recap"):
		return
	if not _require(not host.is_round_complete(), "cancellation clears current round completion"):
		return
	if not _require(not host.complete_round_recap().success, "cancelled cup cannot complete recap"):
		return
	if not _require(not host.advance_to_next_round().success, "cancelled cup cannot advance"):
		return

	# A later complete result cannot recreate discarded state.
	host.get_active_connector().submit_multiplayer_result(_result(["P1", "P2"], [9, 9]))
	await process_frame
	if not _require(host.get_accumulated_scores() == null and host.get_current_round_scores() == null, "cancelled cup rejects later scoring"):
		return
	if not _require(_cancel_count == 1, "later activity calls do not repeat cancellation"):
		return
	print("PS35_CUP_CANCELLATION_RESET_GREEN")
	quit(0)

func _on_activity_cancelled() -> void:
	_cancel_count += 1

func _config() -> ActivityConfigType:
	var config := ActivityConfigType.new()
	config.activity_id = "ps35-cup-cancel"
	var first_definition := _definition("ps35-round-one")
	var second_definition := _definition("ps35-round-two")
	var third_definition := _definition("ps35-round-three")
	var ordered_rounds: Array[MinigameDefinitionType] = [first_definition, second_definition, third_definition]
	config.rounds = ordered_rounds
	config.definition = first_definition
	config.total_rounds = 3
	config.player_inputs = _build_roster()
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
		push_error("PS35_CUP_CANCELLATION_RESET_FAIL: " + message)
		quit(1)
		return false
	return true
