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
	var card_scene = load("res://addons/vial_minigame_framework/ui/player_card.tscn")
	if not _require(card_scene != null, "shared PlayerCard scene exists"):
		return
	var card_script = load("res://addons/vial_minigame_framework/ui/player_card.gd")
	if not _require(card_script != null, "shared PlayerCard script exists"):
		return

	var host := ActivityHostType.new()
	root.add_child(host)
	var definition := MinigameDefinitionType.new()
	definition.game_id = "ps30-turn-highlight"
	definition.scene = load("res://demo/PS01Consumer.tscn")
	definition.uses_turns = true
	var config := ActivityConfigType.new()
	config.activity_id = "ps30-turn-highlight"
	config.definition = definition
	config.player_inputs = _build_roster()
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts turn activity"):
		return
	await process_frame
	var connector = host.get_active_connector()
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
	if not _require(card_one.is_lit(), "J1 card starts lit"):
		return
	if not _require(not card_two.is_lit(), "J2 card starts normal"):
		return
	if not _require(card_one.get_visual_color() == ACTIVE_COLOR, "J1 starts with active color"):
		return
	if not _require(card_two.get_visual_color() == NORMAL_COLOR, "J2 starts with normal color"):
		return
	if not _require(not card_one.has_method("play_score_animation"), "turn card has no prize animation API"):
		return
	if not _require(connector.request_next_turn(), "turn request is accepted"):
		return
	if not _require(not card_one.is_lit() and card_two.is_lit(), "only J2 is lit after turn change"):
		return
	if not _require(card_one.get_visual_color() == NORMAL_COLOR, "J1 returns to normal color"):
		return
	if not _require(card_two.get_visual_color() == ACTIVE_COLOR, "J2 receives active color"):
		return
	print("PS30_PLAYER_CARD_TURN_HIGHLIGHT_GREEN")
	quit(0)

func _build_roster() -> Array[PlayerInput]:
	var roster: Array[PlayerInput] = []
	for index in 2:
		var player := PlayerInput.new()
		player.player_id = "P%d" % (index + 1)
		player.player_name = "Player %d" % (index + 1)
		roster.append(player)
	return roster

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS30_PLAYER_CARD_TURN_HIGHLIGHT_FAIL: " + message)
		quit(1)
		return false
	return true
