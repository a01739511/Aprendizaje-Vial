extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const ActivityScoreboardType = preload("res://addons/vial_minigame_framework/core/models/activity_scoreboard.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")

const TEAM_LEFT_ID := "TEAM_LEFT"
const TEAM_RIGHT_ID := "TEAM_RIGHT"

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var host_probe := ActivityHostType.new()
	var has_scoreboard_method := host_probe.has_method("get_accumulated_scores")
	host_probe.free()
	if not _require(has_scoreboard_method, "Host exposes get_accumulated_scores"):
		return

	for team_mode in [false, true]:
		for count in [2, 3, 4]:
			var host := ActivityHostType.new()
			root.add_child(host)
			var config = ActivityConfigType.new()
			config.activity_id = "ps11-activity-%s-%d" % ["teams" if team_mode else "players", count]
			var definition = MinigameDefinitionType.new()
			definition.game_id = "ps11-consumer"
			definition.scene = load("res://demo/PS01Consumer.tscn")
			config.definition = definition
			config.team_mode = team_mode
			config.player_inputs = _build_roster(count)
			var start_result = host.start_activity(config)
			if not _require(start_result.success, "Host starts the %d-player activity" % count):
				return

			var scoreboard = host.get_accumulated_scores()
			if not _require(scoreboard is ActivityScoreboardType, "Host exposes typed accumulated scores"):
				return
			var expected_ids: Array[String] = _expected_ids(count, team_mode)
			if not _require(
				scoreboard.get_recipient_ids().size() == expected_ids.size(),
				"scoreboard has the exact recipient count"
			):
				return
			for recipient_id in expected_ids:
				var total = scoreboard.get_total(recipient_id)
				if not _require(total != null, "scoreboard identifies %s unambiguously" % recipient_id):
					return
				if not _require(total.points == 0, "%s starts at zero" % recipient_id):
					return
			var snapshot_total = scoreboard.get_total(expected_ids[0])
			snapshot_total.points = 99
			var fresh_scoreboard = host.get_accumulated_scores()
			if not _require(
				fresh_scoreboard.get_total(expected_ids[0]).points == 0,
				"mutating a scoreboard snapshot does not change the Host"
			):
				return

	var individual_host := ActivityHostType.new()
	root.add_child(individual_host)
	var individual_config = ActivityConfigType.new()
	individual_config.activity_id = "ps11-individual"
	var individual_definition = MinigameDefinitionType.new()
	individual_definition.game_id = "ps11-individual-consumer"
	individual_definition.scene = load("res://demo/PS01Consumer.tscn")
	individual_config.definition = individual_definition
	var individual_player := PlayerInput.new()
	individual_player.player_id = "SOLO"
	individual_player.player_name = ""
	if not _require(
		individual_config.set_individual_roster([individual_player]),
		"individual configuration is valid"
	):
		return
	var individual_start_result = individual_host.start_activity(individual_config)
	if not _require(individual_start_result.success, "Host starts individual activity"):
		return
	if not _require(
		individual_host.get_accumulated_scores() == null,
		"individual activity has no accumulated scoreboard"
	):
		return

	print("PS11_INITIAL_ACCUMULATED_SCORES_GREEN")
	quit(0)

func _expected_ids(count: int, team_mode: bool) -> Array[String]:
	if team_mode:
		return [TEAM_RIGHT_ID, TEAM_LEFT_ID]
	var ids: Array[String] = []
	for index in count:
		ids.append("P%d" % (index + 1))
	return ids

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
		push_error("PS11_INITIAL_ACCUMULATED_SCORES_FAIL: " + message)
		quit(1)
		return false
	return true
