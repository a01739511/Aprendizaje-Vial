extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var config = ActivityConfigType.new()
	if not _require(config.has_method("set_player_roster"), "ActivityConfig exposes set_player_roster"):
		return

	for count in [2, 3, 4]:
		var roster: Array[PlayerInput] = _build_roster(count)
		if not _require(
			config.set_player_roster(roster),
			"ActivityConfig accepts %d multiplayer players" % count
		):
			return
		if not _require(
			config.player_inputs.size() == count,
			"ActivityConfig stores the typed roster of %d players" % count
		):
			return

	for count in [0, 1, 5]:
		var roster: Array[PlayerInput] = _build_roster(count)
		if not _require(
			not config.set_player_roster(roster),
			"ActivityConfig rejects %d multiplayer players" % count
		):
			return

	print("PS04_MULTIPLAYER_PLAYER_COUNT_GREEN")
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
		push_error("PS04_MULTIPLAYER_PLAYER_COUNT_FAIL: " + message)
		quit(1)
		return false
	return true

