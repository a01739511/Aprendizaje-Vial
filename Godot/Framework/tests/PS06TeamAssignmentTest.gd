extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")

enum ExpectedTeam {
	NONE = -1,
	LEFT = 0,
	RIGHT = 1,
}

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var config = ActivityConfigType.new()
	if not _require(config.has_method("get_player_team"), "ActivityConfig exposes get_player_team"):
		return

	config.team_mode = false
	if not _require(config.set_player_roster(_build_roster(4)), "ActivityConfig accepts the disabled-team roster"):
		return
	for index in 4:
		if not _require(
			config.get_player_team("P%d" % (index + 1)) == ExpectedTeam.NONE,
			"P%d has no team when team mode is disabled" % (index + 1)
		):
			return

	var expected_teams := [
		ExpectedTeam.RIGHT,
		ExpectedTeam.LEFT,
		ExpectedTeam.LEFT,
		ExpectedTeam.RIGHT,
	]
	for count in [2, 3, 4]:
		config.team_mode = true
		if not _require(
			config.set_player_roster(_build_roster(count)),
			"ActivityConfig accepts the %d-player team roster" % count
		):
			return
		for index in count:
			if not _require(
				config.get_player_team("P%d" % (index + 1)) == expected_teams[index],
				"P%d maps to its column team" % (index + 1)
			):
				return
		for index in range(count, 4):
			if not _require(
				config.get_player_team("P%d" % (index + 1)) == ExpectedTeam.NONE,
				"P%d does not exist in a %d-player roster" % [index + 1, count]
			):
				return

	print("PS06_TEAM_ASSIGNMENT_GREEN")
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
		push_error("PS06_TEAM_ASSIGNMENT_FAIL: " + message)
		quit(1)
		return false
	return true

