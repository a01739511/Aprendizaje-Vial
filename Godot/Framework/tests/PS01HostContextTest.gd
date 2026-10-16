extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const RoundContextType = preload("res://addons/vial_minigame_framework/core/models/round_context.gd")

var _received_context: RoundContextType

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var host := ActivityHostType.new()
	root.add_child(host)
	var consumer_scene: PackedScene = load("res://demo/PS01Consumer.tscn")
	var definition = MinigameDefinitionType.new()
	definition.game_id = "ps01-consumer"
	definition.scene = consumer_scene
	var config = ActivityConfigType.new()
	config.activity_id = "ps01-activity"
	config.definition = definition
	config.rounds.assign([definition, definition, definition])
	config.round_index = 0
	config.total_rounds = 3
	config.player_inputs = _build_roster(2)

	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host instantiates the consumer scene"):
		return
	var connector = host.get_active_connector()
	_require(connector != null, "Host exposes the consumer connector")
	if not _require(connector.has_signal("round_context_received"), "connector exposes its context event"):
		return
	connector.round_context_received.connect(_on_round_context_received)
	await process_frame

	if _received_context == null:
		push_error("PS01_HOST_CONTEXT_FAIL: consumer receives RoundContext through its public signal")
		quit(1)
		return
	_require(_received_context.activity_id == "ps01-activity", "context carries activity identity")
	_require(_received_context.game_id == "ps01-consumer", "context carries game identity")
	_require(_received_context.round_index == 0, "context carries round index")
	_require(_received_context.total_rounds == 3, "context carries total round count")
	print("PS01_HOST_CONTEXT_GREEN")
	quit(0)

func _on_round_context_received(context: RoundContextType) -> void:
	_received_context = context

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
		push_error("PS01_HOST_CONTEXT_FAIL: " + message)
		quit(1)
		return false
	return true
