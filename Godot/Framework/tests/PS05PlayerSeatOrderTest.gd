extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")

enum ExpectedSeat {
	INVALID = -1,
	BOTTOM_RIGHT = 0,
	BOTTOM_LEFT = 1,
	TOP_LEFT = 2,
	TOP_RIGHT = 3,
}

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var config = ActivityConfigType.new()
	if not _require(config.has_method("get_player_seat"), "ActivityConfig exposes get_player_seat"):
		return

	for count in [2, 3, 4]:
		var roster: Array[PlayerInput] = _build_roster(count)
		if not _require(
			config.set_player_roster(roster),
			"ActivityConfig accepts the %d-player roster" % count
		):
			return
		var expected_seats := [
			ExpectedSeat.BOTTOM_RIGHT,
			ExpectedSeat.BOTTOM_LEFT,
			ExpectedSeat.TOP_LEFT,
			ExpectedSeat.TOP_RIGHT,
		]
		for index in count:
			if not _require(
				config.get_player_seat("P%d" % (index + 1)) == expected_seats[index],
				"P%d maps to its stable seat" % (index + 1)
			):
				return
		for index in range(count, 4):
			if not _require(
				config.get_player_seat("P%d" % (index + 1)) == ExpectedSeat.INVALID,
				"P%d does not exist in a %d-player roster" % [index + 1, count]
			):
				return

	print("PS05_PLAYER_SEAT_ORDER_GREEN")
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
		push_error("PS05_PLAYER_SEAT_ORDER_FAIL: " + message)
		quit(1)
		return false
	return true
