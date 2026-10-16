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
	if not _run_invalid_multiplayer(_result(["P1", "UNKNOWN"], [1, 2]), "unknown ID"):
		return
	if not _run_invalid_multiplayer(_result(["P1", "P1"], [1, 2]), "duplicate ID"):
		return
	if not _run_invalid_multiplayer(_result(["P1"], [1]), "missing entry"):
		return
	if not _run_invalid_multiplayer(_result(["P1", "P2"], [-1, 0]), "negative points"):
		return
	if not _run_invalid_multiplayer(_result(["P1", "P2"], [0, 1]), "zero points"):
		return
	if not _run_invalid_multiplayer(_result(["P1", "P2"], [5, 1]), "points above four"):
		return
	if not _run_invalid_individual():
		return

	print("PS16_REJECT_INVALID_RESULTS_GREEN")
	quit(0)

func _run_invalid_multiplayer(invalid_result: MultiplayerRoundResultType, label: String) -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	var config = ActivityConfigType.new()
	config.activity_id = "ps16-%s" % label.replace(" ", "-")
	var definition = MinigameDefinitionType.new()
	definition.game_id = "ps16-consumer"
	definition.scene = load("res://demo/PS01Consumer.tscn")
	config.definition = definition
	config.player_inputs = _build_roster(2)
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts multiplayer case: " + label):
		return false
	_receipt_count = 0
	host.multiplayer_round_result_received.connect(_on_result_received)
	var receipt = host.get_active_connector().submit_multiplayer_result(invalid_result)
	if not _require(not receipt.accepted and receipt.code != 0 and not receipt.message.is_empty(), label + " returns an explicit rejection"):
		return false
	var scores = host.get_accumulated_scores()
	if not _require(scores.get_total("P1").points == 0, label + " leaves P1 unchanged"):
		return false
	if not _require(scores.get_total("P2").points == 0, label + " leaves P2 unchanged"):
		return false
	if not _require(_receipt_count == 0, label + " emits no accepted result"):
		return false
	if not _require(not host.is_round_complete(), label + " leaves the round incomplete"):
		return false

	var valid_result := _result(["P1", "P2"], [2, 3])
	host.get_active_connector().submit_multiplayer_result(valid_result)
	if not _require(_receipt_count == 1, label + " leaves the round open for a valid result"):
		return false
	scores = host.get_accumulated_scores()
	if not _require(scores.get_total("P1").points == 2, label + " accepts valid P1 result"):
		return false
	if not _require(scores.get_total("P2").points == 3, label + " accepts valid P2 result"):
		return false
	return true

func _run_invalid_individual() -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	var config = ActivityConfigType.new()
	config.activity_id = "ps16-individual"
	var definition = MinigameDefinitionType.new()
	definition.game_id = "ps16-individual-consumer"
	definition.scene = load("res://demo/PS01Consumer.tscn")
	config.definition = definition
	var player := PlayerInput.new()
	player.player_id = "SOLO"
	player.player_name = ""
	if not _require(config.set_individual_roster([player]), "individual config is valid"):
		return false
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts individual case"):
		return false
	_receipt_count = 0
	host.multiplayer_round_result_received.connect(_on_result_received)
	host.get_active_connector().submit_multiplayer_result(_result(["SOLO"], [1]))
	if not _require(host.get_accumulated_scores() == null, "individual result has no accumulated total"):
		return false
	if not _require(_receipt_count == 0, "individual multiplayer result emits no accepted result"):
		return false
	return true

func _result(recipient_ids: Array[String], points: Array[int]) -> MultiplayerRoundResultType:
	var result := MultiplayerRoundResultType.new()
	for index in recipient_ids.size():
		var entry := ScoreEntryType.new()
		entry.recipient_id = recipient_ids[index]
		entry.points = points[index]
		result.entries.append(entry)
	return result

func _on_result_received(_result: MultiplayerRoundResultType) -> void:
	_receipt_count += 1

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
		push_error("PS16_REJECT_INVALID_RESULTS_FAIL: " + message)
		quit(1)
		return false
	return true

