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
	first_connector.submit_multiplayer_result(_result(["P1", "P2"], [4, 1]))
	await host.round_recap_presented
	if not _require(host.has_method("get_round_recap_view"), "Host exposes the shared recap view for the completed intermediate round"):
		return
	var recap_view = host.get_round_recap_view()
	if not _require(recap_view != null and recap_view.visible, "Host presents the recap view between rounds"):
		return
	if not _require(recap_view.get_parent() == visual_layer, "recap covers the game in the shared visual layer"):
		return
	var expected_rows: Array[String] = [
		"Ana (J1) | 0 | +4 | 4",
		"Beto (J2) | 0 | +1 | 1",
	]
	if not _require(recap_view.get_visible_rows() == expected_rows, "recap shows previous, round delta, and updated score per player"):
		return
	var score_grid: Control = recap_view.get_node("Panel/Margins/Content/ScoreGrid")
	if not _require(score_grid.get_child_count() == 3, "recap renders one header and one row per player"):
		return
	var headings: HBoxContainer = score_grid.get_child(0)
	if not _require(headings.get_child_count() == 4 and headings.get_child(0).text == "Jugador" and headings.get_child(1).text in ["Anterior", "Antes"] and headings.get_child(2).text in ["Esta ronda", "Ronda"] and headings.get_child(3).text in ["Acumulado", "Total"], "recap displays the score column headings"):
		return
	if not _require(score_grid.get_child(1).name == "Recipient_P1" and score_grid.get_child(2).name == "Recipient_P2", "recap renders each player's row exactly once"):
		return
	if not _require(not host.is_activity_complete() and host.get_active_connector() == first_connector, "the cup waits on the recap before advancing"):
		return
	var home_control = host.get_home_hold_control()
	if not _require(home_control.visible and home_control.z_index > recap_view.z_index, "the persistent home control remains visible above the recap overlay"):
		return
	
	if not _require(not recap_view.has_method("get_continue_button"), "recap advances automatically without a continue action"):
		return
	recap_view.refresh_layout(Vector2(844.0, 390.0))
	var mobile_viewport_size := Vector2(844.0, 390.0)
	var mobile_panel = recap_view.get_node("Panel") as Control
	var mobile_panel_end: Vector2 = mobile_panel.position + mobile_panel.size
	if not _require(mobile_panel.position.x >= 0.0 and mobile_panel.position.y >= 0.0 and mobile_panel_end.x <= mobile_viewport_size.x and mobile_panel_end.y <= mobile_viewport_size.y, "recap panel fits within the mobile viewport: %s + %s" % [mobile_panel.position, mobile_panel.size]):
		return
	var advance_deadline := Time.get_ticks_msec() + 10000
	while host.get_active_connector() == first_connector and Time.get_ticks_msec() < advance_deadline:
		await create_timer(0.1).timeout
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
