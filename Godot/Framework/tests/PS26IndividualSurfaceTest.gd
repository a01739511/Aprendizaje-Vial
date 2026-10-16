extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")

const FORBIDDEN_SURFACE_NODE_NAMES := [
	"turn",
	"turno",
	"seat",
	"asiento",
	"team",
	"equipo",
	"name",
	"nombre",
	"recap",
	"round",
	"ronda",
	"score",
	"marcador",
	"podium",
	"podio",
]

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var probe := ActivityHostType.new()
	if not _require(probe.has_method("create_individual_result_view"), "Host exposes individual result surface"):
		probe.free()
		return
	probe.free()
	if not await _run_case(true):
		return
	if not await _run_case(false):
		return
	print("PS26_INDIVIDUAL_SURFACE_GREEN")
	quit(0)

func _run_case(passed: bool) -> bool:
	var host := ActivityHostType.new()
	root.add_child(host)
	var config = ActivityConfigType.new()
	config.activity_id = "ps26-individual-%s" % ("pass" if passed else "fail")
	var player = load("res://addons/vial_minigame_framework/core/models/player_input.gd").new()
	player.player_id = "SOLO"
	player.player_name = ""
	if not _require(config.set_individual_roster([player]), "individual roster accepts blank name"):
		return false
	var definition := MinigameDefinitionType.new()
	definition.game_id = "ps26-individual-level"
	definition.scene = load("res://demo/PS01Consumer.tscn")
	config.definition = definition
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts individual surface case"):
		return false
	await process_frame
	var result_script = load("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")
	var result = result_script.new()
	result.passed = passed
	host.get_active_connector().call("submit_individual_result", result)
	await process_frame
	var view = host.call("create_individual_result_view")
	if not _require(view != null, "Host creates individual result view"):
		return false
	root.add_child(view)
	var expected_text := "Aprobado" if passed else "No aprobado"
	if not _require(view.get_visible_text() == expected_text, "surface shows the individual result"):
		return false
	if not _require(view.get_node("CenterContainer/ResultPanel/MarginContainer/Content/ResultLabel").visible, "individual result is visible"):
		return false
	if not _require(_has_forbidden_surface_nodes(view) == false, "individual surface has no multiplayer or recap elements"):
		return false
	if not _require(host.get_accumulated_scores() == null, "individual surface has no accumulated scoreboard"):
		return false
	if not _require(host.get_podium() == null, "individual surface has no podium"):
		return false
	if not _require(host.get_round_recap() == null, "individual surface has no recap"):
		return false
	if not _require(config.get_player_seat("SOLO") == ActivityConfigType.Seat.INVALID, "individual surface has no seat"):
		return false
	if not _require(config.get_player_team("SOLO") == ActivityConfigType.Team.NONE, "individual surface has no team"):
		return false
	if not _require(host.get_player_display_name("SOLO") == "", "individual surface has no visible name"):
		return false
	return true

func _has_forbidden_surface_nodes(view: Node) -> bool:
	var all_nodes: Array[Node] = [view]
	all_nodes.append_array(view.find_children("*", "", true, false))
	for node in all_nodes:
		var node_name := node.name.to_lower()
		if FORBIDDEN_SURFACE_NODE_NAMES.has(node_name):
			return true
	return false

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS26_INDIVIDUAL_SURFACE_FAIL: " + message)
		quit(1)
		return false
	return true
