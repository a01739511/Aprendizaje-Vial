extends SceneTree

const HostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const ConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const DefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerType = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var host := HostType.new()
	root.add_child(host)
	var config := _config()
	if not _require(host.start_activity(config).success, "Host starts the declared round"):
		return
	await process_frame
	var connector = host.get_active_connector()
	var snapshot = connector.get_round_context()
	snapshot.activity_id = "changed"
	snapshot.uses_turns = false
	snapshot.active_player_id = "UNKNOWN"
	snapshot.home_edge = DefinitionType.HomeEdge.BOTTOM
	snapshot.active_player_ids.clear()
	snapshot.player_display_names["P1"] = "changed"
	snapshot.score_recipient_ids.clear()
	snapshot.player_score_recipients["P1"] = "UNKNOWN"
	var fresh = connector.get_round_context()
	if not _require(fresh.activity_id == "ps51-isolated" and fresh.uses_turns and fresh.active_player_id == "P1", "returned context snapshots cannot rewrite round identity or turn state"):
		return
	if not _require(connector.get_home_edge() == DefinitionType.HomeEdge.TOP and host.get_home_edge() == DefinitionType.HomeEdge.TOP, "mutating a snapshot cannot move the shared Home control"):
		return
	if not _require(connector.get_active_player_ids() == ["P1", "P2"] and connector.get_score_recipient_ids() == ["P1", "P2"], "snapshot arrays are isolated"):
		return
	if not _require(connector.get_player_display_name("P1") == "Player 1 (J1)" and connector.get_score_recipient_id("P1") == "P1", "snapshot dictionaries are isolated"):
		return
	if not _require(connector.request_next_turn() and connector.get_round_context().active_player_id == "P2" and fresh.active_player_id == "P1", "updates are observable through a fresh snapshot without mutating prior snapshots"):
		return
	var event_host := HostType.new()
	root.add_child(event_host)
	event_host.start_activity(_config())
	var event_connector = event_host.get_active_connector()
	event_connector.round_context_received.connect(_mutate_event_context)
	await process_frame
	if not _require(event_connector.get_active_player_ids() == ["P1", "P2"] and event_connector.get_round_context().uses_turns, "mutating the context event cannot rewrite the connector's stored capabilities"):
		return
	var rapid_host := HostType.new()
	root.add_child(rapid_host)
	rapid_host.start_activity(_config())
	rapid_host.start_activity(_config())
	var contexts: Array[int] = []
	rapid_host.get_active_connector().round_context_received.connect(func(_context): contexts.append(1))
	await process_frame
	if not _require(contexts.size() == 1, "a deferred delivery from a replaced round cannot publish into the new connector"):
		return
	print("PS51_ROUND_CONTEXT_ISOLATION_GREEN")
	quit(0)

func _mutate_event_context(context) -> void:
	context.uses_turns = false
	context.active_player_ids.clear()

func _config() -> ConfigType:
	var config := ConfigType.new()
	config.activity_id = "ps51-isolated"
	var definition := DefinitionType.new()
	definition.game_id = "ps51-game"
	definition.scene = load("res://demo/PS01Consumer.tscn")
	definition.uses_turns = true
	config.definition = definition
	for index in 2:
		var player := PlayerType.new()
		player.player_id = "P%d" % (index + 1)
		player.player_name = "Player %d" % (index + 1)
		config.player_inputs.append(player)
	return config

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS51_ROUND_CONTEXT_ISOLATION_FAIL: " + message)
		quit(1)
		return false
	return true
