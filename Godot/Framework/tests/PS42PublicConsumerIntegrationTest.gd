extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const PlayerInputType = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const RoundContextType = preload("res://addons/vial_minigame_framework/core/models/round_context.gd")
const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")

var _received_context: RoundContextType
var _received_results := 0

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var consumer_scene: PackedScene = load("res://demo/PS42Consumer.tscn")
	if not _require(consumer_scene != null, "the documented consumer scene exists"):
		return
	var host := ActivityHostType.new()
	root.add_child(host)
	host.multiplayer_round_result_received.connect(_on_multiplayer_result_received)
	var definition := MinigameDefinitionType.new()
	definition.game_id = "ps42-documented-consumer"
	definition.scene = consumer_scene
	var config := ActivityConfigType.new()
	config.activity_id = "ps42-public-integration"
	config.definition = definition
	if not _require(config.set_player_roster(_build_roster()), "the documented typed roster is accepted"):
		return
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts the documented consumer scene"):
		return
	var connector = host.get_active_connector()
	if not _require(connector != null, "Host exposes the public connector"):
		return
	if not _require(connector.has_method("get_round_context"), "connector exposes the documented context getter"):
		return
	if not _require(connector.has_method("submit_multiplayer_result"), "connector exposes the documented result submission"):
		return
	connector.round_context_received.connect(_on_round_context_received)
	await process_frame
	if not _require(_received_context != null, "consumer receives RoundContext through its public signal"):
		return
	if not _require(_received_context.game_id == definition.game_id, "context identifies the documented game"):
		return
	if not _require(connector.get_round_context().activity_id == _received_context.activity_id and connector.get_round_context().game_id == _received_context.game_id, "consumer can inspect an isolated snapshot of the same round"):
		return
	var result := MultiplayerRoundResultType.new()
	result.entries.append(_score("P1", 4))
	result.entries.append(_score("P2", 3))
	connector.submit_multiplayer_result(result)
	await process_frame
	if not _require(_received_results == 1, "Host receives one typed result"):
		return
	if not _require(host.is_round_complete(), "Host accepts the completed round"):
		return
	var scores = host.get_accumulated_scores()
	if not _require(scores.get_total("P1").points == 4 and scores.get_total("P2").points == 3, "Host exposes the reported final typed scores"):
		return
	print("PS42_PUBLIC_CONSUMER_INTEGRATION_GREEN")
	quit(0)

func _on_round_context_received(context: RoundContextType) -> void:
	_received_context = context

func _on_multiplayer_result_received(_result: MultiplayerRoundResultType) -> void:
	_received_results += 1

func _build_roster() -> Array[PlayerInputType]:
	var roster: Array[PlayerInputType] = []
	for index in 2:
		var player := PlayerInputType.new()
		player.player_id = "P%d" % (index + 1)
		player.player_name = "Player %d" % (index + 1)
		roster.append(player)
	return roster

func _score(recipient_id: String, points: int) -> ScoreEntryType:
	var entry := ScoreEntryType.new()
	entry.recipient_id = recipient_id
	entry.points = points
	return entry

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS42_PUBLIC_CONSUMER_INTEGRATION_FAIL: " + message)
		quit(1)
		return false
	return true
