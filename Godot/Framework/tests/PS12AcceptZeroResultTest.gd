extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")

var _received_result: MultiplayerRoundResultType
var _receipt_count := 0

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var host := ActivityHostType.new()
	root.add_child(host)
	var config = ActivityConfigType.new()
	config.activity_id = "ps12-zero-result"
	var definition = MinigameDefinitionType.new()
	definition.game_id = "ps12-consumer"
	definition.scene = load("res://demo/PS01Consumer.tscn")
	config.definition = definition
	config.player_inputs = _build_roster(2)
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts multiplayer activity"):
		return
	if not _require(host.has_signal("multiplayer_round_result_received"), "Host exposes result reception"):
		return
	host.multiplayer_round_result_received.connect(_on_result_received)

	var entry := ScoreEntryType.new()
	entry.recipient_id = "P1"
	entry.points = 0
	var second_entry := ScoreEntryType.new()
	second_entry.recipient_id = "P2"
	second_entry.points = 0
	var result := MultiplayerRoundResultType.new()
	result.entries = [entry, second_entry]
	host.get_active_connector().submit_multiplayer_result(result)
	await process_frame

	if not _require(_receipt_count == 1, "Host receives zero result exactly once"):
		return
	if not _require(_received_result == result, "Host preserves submitted zero result"):
		return
	if not _require(_received_result.entries.size() == 2, "Host preserves a complete zero-result entry for every player"):
		return
	if not _require(_received_result.entries[0].recipient_id == "P1", "Host preserves zero result recipient"):
		return
	if not _require(_received_result.entries[0].points == 0, "Host preserves zero points"):
		return
	if not _require(_received_result.entries[1].recipient_id == "P2" and _received_result.entries[1].points == 0, "Host preserves the second player's zero points"):
		return

	print("PS12_ACCEPT_ZERO_RESULT_GREEN")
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
		push_error("PS12_ACCEPT_ZERO_RESULT_FAIL: " + message)
		quit(1)
		return false
	return true
