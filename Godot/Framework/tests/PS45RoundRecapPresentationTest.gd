extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")
const MULTIPLAYER_SHELL_SCENE = preload("res://addons/vial_minigame_framework/ui/multiplayer_shell.tscn")

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var visual_layer := CanvasLayer.new()
	root.add_child(visual_layer)
	var shell = MULTIPLAYER_SHELL_SCENE.instantiate()
	visual_layer.add_child(shell)
	
	var host := ActivityHostType.new()
	root.add_child(host)
	var config := _config()
	var start_result = host.start_activity(config)
	if not _require(start_result.success, "Host starts a two-round multiplayer cup"):
		return
	host.set_shared_shell(shell)
	shell.bind_to_host(host)
	await process_frame
	
	var first_connector = host.get_active_connector()
	first_connector.submit_multiplayer_result(_result(["P1", "P2"], [5, 2]))
	await process_frame
	if not _require(host.has_method("get_round_recap_view"), "Host exposes the shared recap view for the completed intermediate round"):
		return
	var recap_view = host.get_round_recap_view()
	if not _require(recap_view != null and recap_view.visible, "Host presents the recap view between rounds"):
		return
	if not _require(recap_view.get_parent() == visual_layer, "recap covers the game in the shared visual layer"):
		return
	var expected_rows: Array[String] = [
		"Ana (J1) | 0 | +5 | 5",
		"Beto (J2) | 0 | +2 | 2",
	]
	if not _require(recap_view.get_visible_rows() == expected_rows, "recap shows previous, round delta, and updated score per player"):
		return
	var score_grid: GridContainer = recap_view.get_node("Panel/Margins/Content/ScoreGrid")
	if not _require(score_grid.get_child_count() == 12, "recap grid renders one header and one row per player"):
		return
	if not _require(score_grid.get_child(0).text == "Jugador" and score_grid.get_child(1).text == "Anterior" and score_grid.get_child(2).text == "Esta ronda" and score_grid.get_child(3).text == "Total", "recap displays the score column headings"):
		return
	if not _require(score_grid.get_child(4).text == "Ana (J1)" and score_grid.get_child(8).text == "Beto (J2)", "recap grid displays each player exactly once"):
		return
	if not _require(not host.is_activity_complete() and host.get_active_connector() == first_connector, "the cup waits on the recap before advancing"):
		return
	var home_control = host.get_home_hold_control()
	if not _require(home_control.visible and home_control.z_index > recap_view.z_index, "the persistent home control remains visible above the recap overlay"):
		return
	
	var continue_button: Button = recap_view.get_continue_button()
	if not _require(continue_button != null and continue_button.visible, "recap exposes a continue action"):
		return
	recap_view.refresh_layout(Vector2(844.0, 390.0))
	var mobile_viewport_size := Vector2(844.0, 390.0)
	var mobile_panel = recap_view.get_node("Panel") as Control
	var mobile_panel_end: Vector2 = mobile_panel.position + mobile_panel.size
	if not _require(mobile_panel.position.x >= 0.0 and mobile_panel.position.y >= 76.0 and mobile_panel_end.x <= mobile_viewport_size.x and mobile_panel_end.y <= mobile_viewport_size.y, "recap panel fits below the persistent home control on mobile: %s + %s" % [mobile_panel.position, mobile_panel.size]):
		return
	if not _require(continue_button.visible and continue_button.size.x > 0.0 and continue_button.size.y > 0.0, "continue action remains visible inside the narrow mobile viewport"):
		return
	continue_button.pressed.emit()
	await process_frame
	await process_frame
	if not _require(host.get_active_connector() != first_connector, "continuing recap advances to the next round"):
		return
	if not _require(host.get_current_round_scores().get_total("P1").points == 0, "next round starts with local score zero"):
		return
	if not _require(host.get_round_recap_view() == null, "completed recap view is dismissed after advancing"):
		return
	
	print("PS45_ROUND_RECAP_PRESENTATION_GREEN")
	quit(0)

func _config() -> ActivityConfigType:
	var config := ActivityConfigType.new()
	config.activity_id = "ps45-recap-presentation"
	config.player_inputs = _build_roster()
	var first := _definition("ps45-round-one")
	var second := _definition("ps45-round-two")
	var rounds: Array[MinigameDefinitionType] = [first, second]
	config.rounds = rounds
	config.definition = first
	config.total_rounds = rounds.size()
	return config

func _definition(game_id: String) -> MinigameDefinitionType:
	var definition := MinigameDefinitionType.new()
	definition.game_id = game_id
	definition.scene = load("res://demo/PS01Consumer.tscn")
	return definition

func _build_roster() -> Array[PlayerInput]:
	var roster: Array[PlayerInput] = []
	for input in [["P1", "Ana"], ["P2", "Beto"]]:
		var player := PlayerInput.new()
		player.player_id = input[0]
		player.player_name = input[1]
		roster.append(player)
	return roster

func _result(recipient_ids: Array[String], points: Array[int]):
	var result = load("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd").new()
	for index in recipient_ids.size():
		var entry := ScoreEntryType.new()
		entry.recipient_id = recipient_ids[index]
		entry.points = points[index]
		result.entries.append(entry)
	return result

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS45_ROUND_RECAP_PRESENTATION_FAIL: " + message)
		quit(1)
		return false
	return true
