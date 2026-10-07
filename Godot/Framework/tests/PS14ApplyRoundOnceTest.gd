extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")

var _receipt_count := 0

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var host := ActivityHostType.new()
	root.add_child(host)
	var config = ActivityConfigType.new()
	config.activity_id = "ps14-cup"
	var definition = MinigameDefinitionType.new()
	definition.game_id = "ps14-consumer"
	definition.scene = load("res://demo/PS01Consumer.tscn")
	config.definition = definition
	config.player_inputs = _build_roster()
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts the multiplayer cup"):
		return
	host.multiplayer_round_result_received.connect(_on_result_received)

	var result := MultiplayerRoundResultType.new()
	var first_entry := ScoreEntryType.new()
	first_entry.recipient_id = "P1"
	first_entry.points = 3
	result.entries.append(first_entry)
	var second_entry := ScoreEntryType.new()
	second_entry.recipient_id = "P2"
	second_entry.points = 1
	result.entries.append(second_entry)

	var connector = host.get_active_connector()
	connector.submit_multiplayer_result(result)
	connector.submit_multiplayer_result(result)
	await process_frame

	var scores = host.get_accumulated_scores()
	if not _require(scores.get_total("P1").points == 3, "P1 result applies once"):
		return
	if not _require(scores.get_total("P2").points == 1, "P2 result applies once"):
		return
	if not _require(_receipt_count == 1, "Host accepts the round result once"):
		return

	print("PS14_APPLY_ROUND_ONCE_GREEN")
	quit(0)

func _on_result_received(_result: MultiplayerRoundResultType) -> void:
	_receipt_count += 1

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
		push_error("PS14_APPLY_ROUND_ONCE_FAIL: " + message)
		quit(1)
		return false
	return true

