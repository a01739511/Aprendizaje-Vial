extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var host := ActivityHostType.new()
	root.add_child(host)
	var config = ActivityConfigType.new()
	config.activity_id = "ps19-recap-gate"
	config.player_inputs = _build_roster()
	var first_definition := _definition("ps19-round-one")
	var second_definition := _definition("ps19-round-two")
	var ordered_rounds: Array[MinigameDefinitionType] = [first_definition, second_definition]
	config.rounds = ordered_rounds
	config.definition = first_definition
	config.total_rounds = 2
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts the cup"):
		return
	await process_frame

	var first_connector = host.get_active_connector()
	host.get_active_connector().submit_multiplayer_result(_result(["P1", "P2"], [2, 3]))
	await process_frame
	if not _require(host.get_round_recap() != null, "completed round exposes recap"):
		return
	var blocked_advance = host.advance_to_next_round()
	if not _require(not blocked_advance.success, "Host blocks advance while recap is pending"):
		return
	if not _require(host.get_active_connector() == first_connector, "pending recap keeps current connector"):
		return
	if not _require(host.has_method("complete_round_recap"), "Host exposes typed recap completion"):
		return

	var recap_completion_result = host.call("complete_round_recap")
	if not _require(recap_completion_result.success, "Host completes recap"):
		return
	var advance_result = host.advance_to_next_round()
	if not _require(advance_result.success, "Host advances after recap completion"):
		return
	await process_frame
	if not _require(host.get_active_connector() != first_connector, "Host creates the next round once"):
		return
	if not _require(host.get_round_recap() == null, "next round starts with recap cleared"):
		return
	var duplicate_advance = host.advance_to_next_round()
	if not _require(not duplicate_advance.success, "Host rejects a second advance"):
		return

	print("PS19_RECAP_BEFORE_NEXT_ROUND_GREEN")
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
		push_error("PS19_RECAP_BEFORE_NEXT_ROUND_FAIL: " + message)
		quit(1)
		return false
	return true
