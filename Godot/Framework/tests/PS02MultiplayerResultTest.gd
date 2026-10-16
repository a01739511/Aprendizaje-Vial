extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")

var _received_result: MultiplayerRoundResultType
var _receipt_count := 0

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var host := ActivityHostType.new()
	root.add_child(host)
	var consumer_scene: PackedScene = load("res://demo/PS01Consumer.tscn")
	var definition = MinigameDefinitionType.new()
	definition.game_id = "ps02-consumer"
	definition.scene = consumer_scene
	var config = ActivityConfigType.new()
	config.activity_id = "ps02-activity"
	config.definition = definition
	config.round_index = 0
	config.total_rounds = 1
	config.player_inputs = _build_roster(2)

	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host instantiates the consumer scene"):
		return
	var connector = host.get_active_connector()
	if not _require(connector != null, "Host exposes the consumer connector"):
		return
	if not _require(
		connector.has_method("submit_multiplayer_result"),
		"connector exposes submit_multiplayer_result"
	):
		return
	if not _require(
		host.has_signal("multiplayer_round_result_received"),
		"Host exposes multiplayer_round_result_received"
	):
		return
	host.multiplayer_round_result_received.connect(_on_result_received)

	var entry := ScoreEntryType.new()
	entry.recipient_id = "P1"
	entry.points = 4
	var second_entry := ScoreEntryType.new()
	second_entry.recipient_id = "P2"
	second_entry.points = 1
	var result := MultiplayerRoundResultType.new()
	result.entries = [entry, second_entry]
	var receipt = connector.submit_multiplayer_result(result)
	if not _require(receipt.accepted, "connector confirms the final result was accepted"):
		return
	await process_frame

	if not _require(_receipt_count == 1, "Host receives exactly one result signal"):
		return
	if not _require(_received_result == result, "Host receives the submitted result resource"):
		return
	if not _require(_received_result.entries.size() == 2, "Host receives one complete score entry per player"):
		return
	if not _require(
		_received_result.entries[0].recipient_id == "P1",
		"result preserves recipient identity"
	):
		return
	if not _require(_received_result.entries[0].points == 4, "result preserves points"):
		return
	if not _require(_received_result.entries[1].recipient_id == "P2" and _received_result.entries[1].points == 1, "result preserves the other player's final score"):
		return
	print("PS02_MULTIPLAYER_RESULT_GREEN")
	quit(0)

func _on_result_received(result: MultiplayerRoundResultType) -> void:
	_receipt_count += 1
	_received_result = result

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
		push_error("PS02_MULTIPLAYER_RESULT_FAIL: " + message)
		quit(1)
		return false
	return true
