extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")

const INVALID_SEAT := -1
const NONE_TEAM := -1

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var probe = ActivityConfigType.new()
	if not _require(probe.has_method("set_individual_roster"), "ActivityConfig exposes set_individual_roster"):
		return
	if not _require(probe.has_method("is_individual_mode"), "ActivityConfig exposes is_individual_mode"):
		return
	probe = null

	var empty_config = ActivityConfigType.new()
	if not _require(
		not empty_config.set_individual_roster([]),
		"individual configuration rejects an empty roster"
	):
		return
	var two_config = ActivityConfigType.new()
	if not _require(
		not two_config.set_individual_roster(_build_roster(2)),
		"individual configuration rejects a two-player roster"
	):
		return

	var solo_config = ActivityConfigType.new()
	var solo := PlayerInput.new()
	solo.player_id = "SOLO"
	solo.player_name = ""
	if not _require(
		solo_config.set_individual_roster([solo]),
		"individual configuration accepts one unnamed player"
	):
		return
	if not _require(solo_config.is_individual_mode(), "configuration enters individual mode"):
		return
	if not _require(solo_config.player_inputs.size() == 1, "individual configuration stores one player"):
		return
	if not _require(solo_config.get_player_seat("SOLO") == INVALID_SEAT, "individual player has no seat"):
		return
	if not _require(solo_config.get_player_team("SOLO") == NONE_TEAM, "individual player has no team"):
		return

	var host := ActivityHostType.new()
	root.add_child(host)
	var definition = MinigameDefinitionType.new()
	definition.game_id = "ps09-individual"
	definition.scene = load("res://demo/PS01Consumer.tscn")
	solo_config.activity_id = "ps09-activity"
	solo_config.definition = definition
	var start_result = host.start_activity(solo_config)
	if not _require(start_result.success, "Host starts the individual activity"):
		return
	if not _require(host.get_player_display_name("SOLO").is_empty(), "individual Host label is empty"):
		return

	print("PS09_INDIVIDUAL_ACTIVITY_GREEN")
	quit(0)

func _build_roster(count: int) -> Array[PlayerInput]:
	var roster: Array[PlayerInput] = []
	for index in count:
		var player := PlayerInput.new()
		player.player_id = "P%d" % (index + 1)
		roster.append(player)
	return roster

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS09_INDIVIDUAL_ACTIVITY_FAIL: " + message)
		quit(1)
		return false
	return true
