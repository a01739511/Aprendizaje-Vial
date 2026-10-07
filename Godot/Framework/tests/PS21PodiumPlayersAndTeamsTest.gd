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
	var probe := ActivityHostType.new()
	if not _require(probe.has_method("get_podium"), "Host exposes typed podium getter"):
		probe.free()
		return
	if not _require(probe.has_method("create_podium_view"), "Host exposes podium view component"):
		probe.free()
		return
	probe.free()

	if not await _run_player_podium():
		return
	if not await _run_team_podium():
		return

	print("PS21_PODIUM_PLAYERS_AND_TEAMS_GREEN")
	quit(0)

func _run_player_podium() -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	var config = ActivityConfigType.new()
	config.activity_id = "ps21-players"
	config.player_inputs = _build_roster(["Ana", "Bruno", "Carla"])
	config.definition = _definition("ps21-player-round")
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts players activity"):
		return false
	await process_frame
	if not _require(host.call("get_podium") == null, "podium is unavailable before cup completion"):
		return false
	host.get_active_connector().submit_multiplayer_result(_result(["P1", "P2", "P3"], [2, 8, 5]))
	await process_frame
	var podium = host.call("get_podium")
	if not _require(podium != null, "players podium is available after completion"):
		return false
	if not _require(podium.entries.size() == 3, "players podium has three entries"):
		return false
	if not _verify_entry(podium.entries[0], "P2", 8, "Bruno (J2)", ["P2"], ["Bruno (J2)"]):
		return false
	if not _verify_entry(podium.entries[1], "P3", 5, "Carla (J3)", ["P3"], ["Carla (J3)"]):
		return false
	if not _verify_entry(podium.entries[2], "P1", 2, "Ana (J1)", ["P1"], ["Ana (J1)"]):
		return false
	var view = host.call("create_podium_view")
	if not _require(view != null, "Host creates players podium view"):
		return false
	root.add_child(view)
	var visible_texts: Array[String] = view.get_visible_entry_texts()
	if not _require(visible_texts.size() == 3, "players podium view exposes three rows"):
		return false
	if not _require(visible_texts[0].contains("P2") and visible_texts[0].contains("Bruno (J2)"), "players podium view exposes winner ID and name"):
		return false
	return true

func _run_team_podium() -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	var config = ActivityConfigType.new()
	config.activity_id = "ps21-teams"
	config.team_mode = true
	config.player_inputs = _build_roster(["Ana", "Bruno", "Carla", "Diego"])
	config.definition = _definition("ps21-team-round")
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts teams activity"):
		return false
	await process_frame
	host.get_active_connector().submit_multiplayer_result(_result(["TEAM_RIGHT", "TEAM_LEFT"], [9, 5]))
	await process_frame
	var podium = host.call("get_podium")
	if not _require(podium != null, "teams podium is available after completion"):
		return false
	if not _require(podium.entries.size() == 2, "teams podium has two entries"):
		return false
	if not _verify_entry(podium.entries[0], "TEAM_RIGHT", 9, "Equipo derecha", ["P1", "P4"], ["Ana (J1)", "Diego (J4)"]):
		return false
	if not _verify_entry(podium.entries[1], "TEAM_LEFT", 5, "Equipo izquierda", ["P2", "P3"], ["Bruno (J2)", "Carla (J3)"]):
		return false
	var view = host.call("create_podium_view")
	if not _require(view != null, "Host creates teams podium view"):
		return false
	root.add_child(view)
	var visible_texts: Array[String] = view.get_visible_entry_texts()
	if not _require(visible_texts.size() == 2, "teams podium view exposes two rows"):
		return false
	if not _require(visible_texts[0].contains("TEAM_RIGHT") and visible_texts[0].contains("Diego (J4)"), "teams podium view exposes grouped members"):
		return false
	return true

func _verify_entry(entry, recipient_id: String, points: int, display_name: String, member_ids: Array[String], member_names: Array[String]) -> bool:
	if not _require(entry.recipient_id == recipient_id, "podium entry recipient matches %s" % recipient_id):
		return false
	if not _require(entry.points == points, "podium entry points match %s" % recipient_id):
		return false
	if not _require(entry.display_name == display_name, "podium entry display name matches %s" % recipient_id):
		return false
	if not _require(entry.member_ids == member_ids, "podium entry member IDs match %s" % recipient_id):
		return false
	if not _require(entry.member_names == member_names, "podium entry member names match %s" % recipient_id):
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

func _build_roster(names: Array[String]) -> Array[PlayerInput]:
	var roster: Array[PlayerInput] = []
	for index in names.size():
		var player := PlayerInput.new()
		player.player_id = "P%d" % (index + 1)
		player.player_name = names[index]
		roster.append(player)
	return roster

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS21_PODIUM_PLAYERS_AND_TEAMS_FAIL: " + message)
		quit(1)
		return false
	return true
