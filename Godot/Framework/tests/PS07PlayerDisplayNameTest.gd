extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var host_probe := ActivityHostType.new()
	var has_display_name_method := host_probe.has_method("get_player_display_name")
	host_probe.free()
	if not _require(has_display_name_method, "Host exposes get_player_display_name"):
		return

	var expected_names: Array[String] = ["Ana", "Pepito", "Carla", "Dani"]
	for count in [2, 3, 4]:
		var host := ActivityHostType.new()
		root.add_child(host)
		var config = ActivityConfigType.new()
		config.activity_id = "ps07-activity-%d" % count
		var definition = MinigameDefinitionType.new()
		definition.game_id = "ps07-consumer"
		definition.scene = load("res://demo/PS01Consumer.tscn")
		config.definition = definition
		config.player_inputs = _build_roster(count, expected_names)
		var start_result = host.start_activity(config)
		if not _require(start_result.success, "Host starts the %d-player activity" % count):
			return
		for index in count:
			var expected := "%s (J%d)" % [expected_names[index], index + 1]
			if not _require(
				host.get_player_display_name("P%d" % (index + 1)) == expected,
				"Host formats player %d display name" % (index + 1)
			):
				return

	print("PS07_PLAYER_DISPLAY_NAME_GREEN")
	quit(0)

func _build_roster(count: int, names: Array[String]) -> Array[PlayerInput]:
	var roster: Array[PlayerInput] = []
	for index in count:
		var player := PlayerInput.new()
		player.player_id = "P%d" % (index + 1)
		player.player_name = names[index]
		roster.append(player)
	return roster

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS07_PLAYER_DISPLAY_NAME_FAIL: " + message)
		quit(1)
		return false
	return true
