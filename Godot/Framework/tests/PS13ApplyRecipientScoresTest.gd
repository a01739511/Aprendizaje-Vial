extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")

const TEAM_LEFT_ID := "TEAM_LEFT"
const TEAM_RIGHT_ID := "TEAM_RIGHT"

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	for count in [2, 3, 4]:
		var player_host = _start_host(count, false)
		var player_result := MultiplayerRoundResultType.new()
		for index in count:
			var player_entry := ScoreEntryType.new()
			player_entry.recipient_id = "P%d" % (index + 1)
			player_entry.points = index + 1
			player_result.entries.append(player_entry)
		player_host.get_active_connector().submit_multiplayer_result(player_result)
		await process_frame
		var player_scores = player_host.get_accumulated_scores()
		for index in count:
			var player_total = player_scores.get_total("P%d" % (index + 1))
			if not _require(
				player_total.points == index + 1,
				"player %d receives its result delta" % (index + 1)
			):
				return

		var team_host = _start_host(count, true)
		var team_result := MultiplayerRoundResultType.new()
		var right_entry := ScoreEntryType.new()
		right_entry.recipient_id = TEAM_RIGHT_ID
		right_entry.points = 4
		team_result.entries.append(right_entry)
		var left_entry := ScoreEntryType.new()
		left_entry.recipient_id = TEAM_LEFT_ID
		left_entry.points = 3
		team_result.entries.append(left_entry)
		team_host.get_active_connector().submit_multiplayer_result(team_result)
		await process_frame
		var team_scores = team_host.get_accumulated_scores()
		if not _require(team_scores.get_total(TEAM_RIGHT_ID).points == 4, "right team receives its final result delta"):
			return
		if not _require(team_scores.get_total(TEAM_LEFT_ID).points == 3, "left team receives its final result delta"):
			return

	print("PS13_APPLY_RECIPIENT_SCORES_GREEN")
	quit(0)

func _start_host(count: int, team_mode: bool):
	var host := ActivityHostType.new()
	root.add_child(host)
	var config = ActivityConfigType.new()
	config.activity_id = "ps13-activity-%d-%s" % [count, "teams" if team_mode else "players"]
	var definition = MinigameDefinitionType.new()
	definition.game_id = "ps13-consumer"
	definition.scene = load("res://demo/PS01Consumer.tscn")
	config.definition = definition
	config.team_mode = team_mode
	config.player_inputs = _build_roster(count)
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts the %d-player activity" % count):
		return host
	return host

func _build_roster(count: int) -> Array[PlayerInput]:
	var roster: Array[PlayerInput] = []
	for index in count:
		var player := PlayerInput.new()
		player.player_id = "P%d" % (index + 1)
		player.player_name = "Player %d" % (index + 1)
		roster.append(player)
	return roster

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS13_APPLY_RECIPIENT_SCORES_FAIL: " + message)
		quit(1)
		return false
	return true

