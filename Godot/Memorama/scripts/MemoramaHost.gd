extends Node
class_name MemoramaHost

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInputType = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const MAIN_SCENE = preload("res://minigames/memorama/scenes/Main.tscn")
const MULTIPLAYER_SHELL_SCENE = preload("res://addons/vial_minigame_framework/ui/multiplayer_shell.tscn")
const REWARD_EFFECT_SCENE = preload("res://addons/vial_minigame_framework/ui/reward_character_effect.tscn")
const POLICE_CHARACTER_TEXTURE: Texture2D = preload("res://assets/art/characters/policia.png")

var _activity_host: ActivityHostType
var _shared_shell
var _visual_layer: CanvasLayer
var _reward_effects: Array[Control] = []
var _result_view: Control

func _ready() -> void:
	_activity_host = ActivityHostType.new()
	add_child(_activity_host)
	if get_tree().current_scene == self:
		start_game(_standalone_player_count(), _standalone_team_mode())

func start_game(
		player_count: int,
		team_mode: bool,
		player_names: Array[String] = [],
		character_textures: Array[Texture2D] = [POLICE_CHARACTER_TEXTURE]
) -> Resource:
	if _activity_host == null:
		_activity_host = ActivityHostType.new()
		add_child(_activity_host)
	var definition := MinigameDefinitionType.new()
	definition.game_id = "memorama"
	definition.scene = MAIN_SCENE
	definition.uses_turns = true
	definition.home_edge = MinigameDefinitionType.HomeEdge.LEFT
	definition.audio_toggle_edge = MinigameDefinitionType.HomeEdge.LEFT
	definition.selected_shared_components = (
		MinigameDefinitionType.SharedComponent.PLAYER_CARDS
		| MinigameDefinitionType.SharedComponent.REWARD_CHARACTERS
	)
	var config := ActivityConfigType.new()
	config.activity_id = "memorama-activity"
	config.definition = definition
	config.team_mode = team_mode
	if character_textures.size() == 1:
		config.shared_character_texture = character_textures[0]
	for player_index in range(player_count):
		var player := PlayerInputType.new()
		player.player_id = "P%d" % (player_index + 1)
		if player_names.size() == player_count:
			player.player_name = player_names[player_index]
		else:
			player.player_name = "Jugador %d" % (player_index + 1)
		if character_textures.size() == player_count:
			player.character_texture = character_textures[player_index]
		config.player_inputs.append(player)
	var result = _activity_host.start_activity(config)
	if result.success:
		_install_shared_visuals()
	return result

func get_activity_host() -> ActivityHostType:
	return _activity_host

func get_active_minigame() -> Node:
	if _activity_host == null:
		return null
	var connector = _activity_host.get_active_connector()
	if connector == null:
		return null
	return connector.get_parent() as Node

func get_shared_shell():
	return _shared_shell

func get_reward_effect_count() -> int:
	return _reward_effects.size()

func get_result_view() -> Control:
	return _result_view

func _install_shared_visuals() -> void:
	if _shared_shell != null and is_instance_valid(_shared_shell):
		return
	_visual_layer = CanvasLayer.new()
	_visual_layer.layer = 3
	add_child(_visual_layer)
	if not _activity_host.activity_completed.is_connected(_on_activity_completed):
		_activity_host.activity_completed.connect(_on_activity_completed)
	_shared_shell = MULTIPLAYER_SHELL_SCENE.instantiate()
	_shared_shell.name = "SharedMultiplayerShell"
	_visual_layer.add_child(_shared_shell)
	_activity_host.set_shared_shell(_shared_shell)
	_shared_shell.bind_to_host(_activity_host)
	_reward_effects.clear()
	for player_id in _activity_host.get_active_player_ids():
		var reward = REWARD_EFFECT_SCENE.instantiate()
		reward.name = "RewardEffect_%s" % player_id
		_visual_layer.add_child(reward)
		reward.z_index = -1
		reward.bind_to_host(_activity_host, player_id)
		_reward_effects.append(reward)

func _on_activity_completed(_final_scores) -> void:
	_result_view = _activity_host.create_podium_view()
	if _result_view == null:
		return
	_result_view.name = "SharedPodiumView"
	_visual_layer.add_child(_result_view)

func _standalone_player_count() -> int:
	for argument in OS.get_cmdline_user_args():
		if argument.begins_with("--players="):
			return int(argument.trim_prefix("--players="))
	return 4

func _standalone_team_mode() -> bool:
	for argument in OS.get_cmdline_user_args():
		if argument == "--team-mode" or argument == "--team-mode=true":
			return true
	return false
