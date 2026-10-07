extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	if not await _run_player_ties():
		return
	if not await _run_team_ties():
		return
	print("PS22_COMPETITION_RANKING_TIES_GREEN")
	quit(0)

func _run_player_ties() -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	var config = ActivityConfigType.new()
	config.activity_id = "ps22-player-ties"
	config.player_inputs = _build_roster(4)
	config.definition = _definition("ps22-player-round")
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts player tie activity"):
		return false
	await process_frame
	host.get_active_connector().submit_multiplayer_result(_result(["P1", "P2", "P3", "P4"], [10, 7, 7, 2]))
	await process_frame
	var podium = host.get_podium()
	if not _require(podium != null, "player podium exists"):
		return false
	var expected_ranks := [1, 2, 2, 4]
	for index in expected_ranks.size():
		if not _require(podium.entries[index].rank == expected_ranks[index], "player rank %d follows competition ranking" % index):
			return false
	if not _require(podium.entries[1].recipient_id == "P2" and podium.entries[2].recipient_id == "P3", "player ties preserve roster order without tie breaking"):
		return false
	var view = host.create_podium_view()
	if not _require(view != null, "Host creates player tie view"):
		return false
	root.add_child(view)
	var visible_texts: Array[String] = view.get_visible_entry_texts()
	if not _require(visible_texts.size() == 4, "player tie view exposes four rows"):
		return false
	if not _require(visible_texts[0].begins_with("1.") and visible_texts[1].begins_with("2.") and visible_texts[2].begins_with("2.") and visible_texts[3].begins_with("4."), "player tie view shows repeated and skipped ranks"):
		return false
	return true

func _run_team_ties() -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	var config = ActivityConfigType.new()
	config.activity_id = "ps22-team-ties"
	config.team_mode = true
	config.player_inputs = _build_roster(4)
	config.definition = _definition("ps22-team-round")
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts team tie activity"):
		return false
	await process_frame
	host.get_active_connector().submit_multiplayer_result(_result(["TEAM_RIGHT", "TEAM_LEFT"], [8, 8]))
	await process_frame
	var podium = host.get_podium()
	if not _require(podium != null, "team podium exists"):
		return false
	if not _require(podium.entries.size() == 2, "team podium exposes both teams"):
		return false
	if not _require(podium.entries[0].rank == 1 and podium.entries[1].rank == 1, "tied teams share first place"):
		return false
	var view = host.create_podium_view()
	if not _require(view != null, "Host creates team tie view"):
		return false
	root.add_child(view)
	var visible_texts: Array[String] = view.get_visible_entry_texts()
	if not _require(visible_texts.size() == 2, "team tie view exposes two rows"):
		return false
	if not _require(visible_texts[0].begins_with("1.") and visible_texts[1].begins_with("1."), "team tie view repeats first place"):
		return false
	return true

func _definition(game_id: String) -> MinigameDefinitionType:
	var definition := MinigameDefinitionType.new()
	definition.game_id = game_id
	definition.scene = load("res://demo/PS01Consumer.tscn")
	return definition

func _result(recipient_ids: Array[String], points: Array[int]) -> MultiplayerRoundResultType:
	var result := MultiplayerRoundResultType.new()
	for index in recipient_ids.size():
		var entry := ScoreEntryType.new()
		entry.recipient_id = recipient_ids[index]
		entry.points = points[index]
		result.entries.append(entry)
	return result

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
		push_error("PS22_COMPETITION_RANKING_TIES_FAIL: " + message)
		quit(1)
		return false
	return true
