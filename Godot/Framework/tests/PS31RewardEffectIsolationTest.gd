extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")

const NORMAL_COLOR := Color("#6f50b8")
const ACTIVE_COLOR := Color("#f5ca53")

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var reward_scene = load("res://addons/vial_minigame_framework/ui/reward_character_effect.tscn")
	if not _require(reward_scene != null, "shared reward effect scene exists"):
		return
	var reward_script = load("res://addons/vial_minigame_framework/ui/reward_character_effect.gd")
	if not _require(reward_script != null, "shared reward effect script exists"):
		return
	if not await _run_turn_then_reward(reward_scene):
		return
	if not await _run_reward_then_turn(reward_scene):
		return
	print("PS31_REWARD_EFFECT_ISOLATION_GREEN")
	quit(0)

func _run_turn_then_reward(reward_scene) -> bool:
	var host := _create_turn_host("ps31-turn-reward")
	if host == null:
		return false
	await process_frame
	var connector = host.get_active_connector()
	var cards = _mount_cards(connector)
	var reward = reward_scene.instantiate()
	root.add_child(reward)
	if not _require(connector.request_next_turn(), "turn activates before reward"):
		return false
	var first_color = cards[0].get_visual_color()
	var second_color = cards[1].get_visual_color()
	if not _require(not cards[0].is_lit() and cards[1].is_lit(), "turn state is active before reward"):
		return false
	if not _require(not reward.is_reward_active(), "turn change alone does not activate reward"):
		return false
	reward.play_reward(_make_texture())
	if not _require(reward.is_reward_active(), "reward effect activates"):
		return false
	if not _require(cards[0].get_visual_color() == first_color and cards[1].get_visual_color() == second_color, "reward leaves turn colors unchanged"):
		return false
	if not _require(not cards[0].has_method("play_reward"), "PlayerCard has no reward trigger"):
		return false
	return true

func _run_reward_then_turn(reward_scene) -> bool:
	var host := _create_turn_host("ps31-reward-turn")
	if host == null:
		return false
	await process_frame
	var connector = host.get_active_connector()
	var cards = _mount_cards(connector)
	var reward = reward_scene.instantiate()
	root.add_child(reward)
	reward.play_reward(_make_texture())
	if not _require(reward.is_reward_active(), "reward activates before turn"):
		return false
	if not _require(cards[0].is_lit() and not cards[1].is_lit(), "initial turn state is visible"):
		return false
	var reward_state_before_turn: bool = reward.is_reward_active()
	if not _require(connector.request_next_turn(), "turn request is accepted after reward"):
		return false
	if not _require(not cards[0].is_lit() and cards[1].is_lit(), "turn changes card highlight after reward"):
		return false
	if not _require(reward.is_reward_active() == reward_state_before_turn, "turn leaves reward state unchanged"):
		return false
	return true

func _create_turn_host(activity_id: String) -> ActivityHostType:
	var host := ActivityHostType.new()
	root.add_child(host)
	var definition := MinigameDefinitionType.new()
	definition.game_id = activity_id
	definition.scene = load("res://demo/PS01Consumer.tscn")
	definition.uses_turns = true
	var config := ActivityConfigType.new()
	config.activity_id = activity_id
	config.definition = definition
	config.player_inputs = _build_roster()
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts reward isolation activity"):
		return null
	return host

func _mount_cards(connector):
	var card_scene = load("res://addons/vial_minigame_framework/ui/player_card.tscn")
	var card_one = card_scene.instantiate()
	var card_two = card_scene.instantiate()
	card_one.player_id = "P1"
	card_two.player_id = "P2"
	card_one.normal_color = NORMAL_COLOR
	card_two.normal_color = NORMAL_COLOR
	card_one.active_color = ACTIVE_COLOR
	card_two.active_color = ACTIVE_COLOR
	card_one.transition_duration = 0.0
	card_two.transition_duration = 0.0
	root.add_child(card_one)
	root.add_child(card_two)
	card_one.bind_to_connector(connector)
	card_two.bind_to_connector(connector)
	return [card_one, card_two]

func _build_roster() -> Array[PlayerInput]:
	var roster: Array[PlayerInput] = []
	for index in 2:
		var player := PlayerInput.new()
		player.player_id = "P%d" % (index + 1)
		player.player_name = "Player %d" % (index + 1)
		roster.append(player)
	return roster

func _make_texture() -> Texture2D:
	var image := Image.create(2, 2, false, Image.FORMAT_RGBA8)
	image.fill(Color.WHITE)
	return ImageTexture.create_from_image(image)

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS31_REWARD_EFFECT_ISOLATION_FAIL: " + message)
		quit(1)
		return false
	return true
