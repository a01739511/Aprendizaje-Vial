extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")

const VIEWPORT_SIZE := Vector2(1280.0, 800.0)
const PLAYFIELD_REGION := Rect2(0.0, 0.0, 1280.0, 800.0)

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var shell_script = load("res://addons/vial_minigame_framework/ui/multiplayer_shell.gd")
	if not _require(shell_script != null, "shared shell script exists"):
		return
	var shell_probe = shell_script.new()
	if not _require(shell_probe.has_method("bind_to_host"), "shared shell binds to Host"):
		shell_probe.free()
		return
	if not _require(shell_probe.has_method("get_player_card_ids"), "shared shell exposes roster cards"):
		shell_probe.free()
		return
	shell_probe.free()

	if not await _run_multiplayer_baseline():
		return
	if not await _run_individual_layout():
		return
	print("PS40_INDIVIDUAL_SHELL_LAYOUT_GREEN")
	quit(0)

func _run_multiplayer_baseline() -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	if not _require(host.start_activity(_multiplayer_config()).success, "Host starts multiplayer baseline"):
		return false
	await process_frame
	var shell = _create_shell()
	shell.bind_to_host(host)
	await process_frame
	if not _require(shell.get_player_card_ids().size() == 2, "multiplayer shell still shows player cards"):
		return false
	if not _require(shell.get_game_region_rect() == PLAYFIELD_REGION, "multiplayer game viewport remains full under the overlay"):
		return false
	return true

func _run_individual_layout() -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	if not _require(host.start_activity(_individual_config()).success, "Host starts individual activity"):
		return false
	await process_frame
	var home = host.get_home_hold_control()
	if not _require(home != null and home.get_bound_host() == host, "individual activity owns persistent home control"):
		return false
	var shell = _create_shell()
	shell.bind_to_host(host)
	await process_frame
	if not _require(shell.get_player_card_ids().is_empty(), "individual shell creates no player cards"):
		return false
	var individual_region: Rect2 = shell.get_game_region_rect()
	if not _require(individual_region == PLAYFIELD_REGION, "individual playfield uses the same full-width area"):
		return false
	if not _require(individual_region.intersects(home.get_global_rect()), "individual framework controls overlay the game viewport"):
		return false
	if not _require(host.get_home_hold_control() == home and home.get_bound_host() == host, "shell keeps the same Host home control"):
		return false
	return true

func _create_shell():
	var shell_scene = load("res://addons/vial_minigame_framework/ui/multiplayer_shell.tscn")
	var shell = shell_scene.instantiate()
	root.add_child(shell)
	shell.set_anchors_preset(Control.PRESET_TOP_LEFT)
	shell.position = Vector2.ZERO
	shell.size = VIEWPORT_SIZE
	return shell

func _multiplayer_config() -> ActivityConfigType:
	var config := ActivityConfigType.new()
	config.activity_id = "ps40-multiplayer"
	config.definition = _definition("ps40-multiplayer-game")
	for index in 2:
		var player := PlayerInput.new()
		player.player_id = "P%d" % (index + 1)
		player.player_name = "Player %d" % (index + 1)
		config.player_inputs.append(player)
	return config

func _individual_config() -> ActivityConfigType:
	var config := ActivityConfigType.new()
	config.activity_id = "ps40-individual"
	var player := PlayerInput.new()
	player.player_id = "SOLO"
	player.player_name = ""
	config.set_individual_roster([player])
	config.definition = _definition("ps40-individual-game")
	return config

func _definition(game_id: String) -> MinigameDefinitionType:
	var definition := MinigameDefinitionType.new()
	definition.game_id = game_id
	definition.scene = load("res://demo/PS01Consumer.tscn")
	return definition

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS40_INDIVIDUAL_SHELL_LAYOUT_FAIL: " + message)
		quit(1)
		return false
	return true
