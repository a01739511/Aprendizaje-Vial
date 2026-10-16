extends SceneTree

const HostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const ConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const DefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerType = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")

var _pressed_players: Array[String] = []

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	for mode in ["multiplayer", "disabled", "individual"]:
		var host := HostType.new()
		root.add_child(host)
		host.start_activity(_config(mode))
		await process_frame
		var connector = host.get_active_connector()
		if not _require(connector.has_signal("corner_action_pressed"), "corner input reaches a minigame through its one connector"):
			return
		_pressed_players.clear()
		connector.corner_action_pressed.connect(func(player_id): _pressed_players.append(player_id))
		var shell = load("res://addons/vial_minigame_framework/ui/multiplayer_shell.tscn").instantiate()
		root.add_child(shell)
		host.set_shared_shell(shell)
		shell.bind_to_host(host)
		shell.corner_button_pressed.emit(ConfigType.Seat.BOTTOM_RIGHT, "P1")
		var expected: Array[String] = []
		if mode == "multiplayer":
			expected.append("P1")
		if not _require(_pressed_players == expected, "corner input respects mode and declared components"):
			return
		shell.corner_button_pressed.emit(ConfigType.Seat.BOTTOM_LEFT, "P1")
		shell.corner_button_pressed.emit(ConfigType.Seat.BOTTOM_RIGHT, "UNKNOWN")
		var late_regions: Array[Rect2] = []
		connector.game_region_changed.connect(func(region): late_regions.append(region))
		host.cancel_activity()
		shell.corner_button_pressed.emit(ConfigType.Seat.BOTTOM_RIGHT, "P1")
		shell.game_region_changed.emit(Rect2(0.0, 0.0, 640.0, 360.0))
		if not _require(_pressed_players == expected, "invalid identities, seats and closed rounds emit no corner action"):
			return
		if not _require(late_regions.is_empty(), "a closed connector receives no later presentation updates"):
			return
		shell.queue_free()
		host.queue_free()
		await process_frame
	print("PS53_CORNER_CONNECTOR_INPUT_GREEN")
	quit(0)

func _config(mode: String) -> ConfigType:
	var config := ConfigType.new()
	config.activity_id = "ps53-input-" + mode
	var definition := DefinitionType.new()
	definition.game_id = "ps53-game"
	definition.scene = load("res://demo/PS01Consumer.tscn")
	definition.shared_component_transition_duration_seconds = 0.0
	if mode != "disabled":
		definition.selected_shared_components = DefinitionType.SharedComponent.CORNER_ACTIONS
	config.definition = definition
	if mode == "individual":
		config.mode = ConfigType.Mode.INDIVIDUAL
	for index in (1 if mode == "individual" else 2):
		var player := PlayerType.new()
		player.player_id = "P%d" % (index + 1)
		player.player_name = "Player %d" % (index + 1)
		config.player_inputs.append(player)
	return config

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS53_CORNER_CONNECTOR_INPUT_FAIL: " + message)
		quit(1)
		return false
	return true
