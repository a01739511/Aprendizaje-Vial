extends Node

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInputType = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const MINIGAME_CATALOG = preload("res://scripts/temporary_minigame_catalog.gd")
const MULTIPLAYER_SHELL = preload("res://addons/vial_minigame_framework/ui/multiplayer_shell.tscn")
const CONTROLLER_PANEL = preload("res://scripts/framework_controller.gd")

var _host: ActivityHostType
var _visual_layer: CanvasLayer
var _shell: Control
var _result_view: Control
var _controller_panel
var _individual_mode := false

func _ready() -> void:
	var arguments := OS.get_cmdline_user_args()
	_individual_mode = arguments.has("--verify-individual") or arguments.has("--individual") or arguments.has("--individual-pass-showcase") or arguments.has("--individual-fail-showcase")
	_visual_layer = CanvasLayer.new()
	_visual_layer.layer = 3
	add_child(_visual_layer)
	_shell = MULTIPLAYER_SHELL.instantiate()
	_shell.z_index = 100
	_visual_layer.add_child(_shell)
	_shell.corner_button_pressed.connect(_on_corner_button_pressed)
	if _has_automated_scenario(arguments):
		if not _start_activity(_build_config()):
			_fail("ActivityHost rejected the example setup.")
			return
		_run_requested_scenario(arguments)
		return
	_controller_panel = CONTROLLER_PANEL.new()
	_visual_layer.add_child(_controller_panel)
	_shell.move_to_front()
	_controller_panel.activity_start_requested.connect(_start_activity)
	_controller_panel.set_initial_mode(arguments.has("--individual"))
	if not _start_activity(_controller_panel.build_default_config()):
		_fail("ActivityHost rejected the controller setup.")
		return
	_controller_panel.show_test_page()

func _has_automated_scenario(arguments: PackedStringArray) -> bool:
	for argument in ["--verify", "--verify-individual", "--individual-pass-showcase", "--individual-fail-showcase", "--showcase", "--cup-showcase", "--cancel-demo"]:
		if arguments.has(argument):
			return true
	return false

func _run_requested_scenario(arguments: PackedStringArray) -> void:
	if arguments.has("--verify"):
		call_deferred("_run_multiplayer_verification")
	elif arguments.has("--verify-individual"):
		call_deferred("_run_individual_verification")
	elif arguments.has("--individual-pass-showcase"):
		call_deferred("_run_individual_result_showcase", true)
	elif arguments.has("--individual-fail-showcase"):
		call_deferred("_run_individual_result_showcase", false)
	elif arguments.has("--showcase"):
		call_deferred("_run_visual_showcase")
	elif arguments.has("--cup-showcase"):
		call_deferred("_run_cup_showcase")
	elif arguments.has("--cancel-demo"):
		call_deferred("_run_cancellation_showcase")

func _start_activity(config: ActivityConfigType) -> bool:
	var candidate := ActivityHostType.new()
	add_child(candidate)
	candidate.activity_completed.connect(_on_activity_completed)
	candidate.individual_level_completed.connect(_on_individual_level_completed)
	candidate.activity_cancelled.connect(_on_activity_cancelled)
	candidate.home_requested.connect(_on_home_requested)
	var start_result = candidate.start_activity(config)
	if not start_result.success:
		candidate.queue_free()
		if _controller_panel != null:
			_controller_panel.set_status_message("No se pudo iniciar: %s" % start_result.message)
		return false
	var previous_host := _host
	if is_instance_valid(_result_view):
		_result_view.queue_free()
	_result_view = null
	if previous_host != null and is_instance_valid(previous_host):
		var old_recap = previous_host.get_round_recap_view()
		if is_instance_valid(old_recap):
			old_recap.queue_free()
	_host = candidate
	_host.set_shared_shell(_shell)
	_shell.bind_to_host(_host)
	if _controller_panel != null:
		_controller_panel.bind_to_host(_host)
		_controller_panel.show_test_page()
		_controller_panel.set_status_message("Nivel en curso" if _host.is_individual_activity() else "Copa en curso")
	if previous_host != null and is_instance_valid(previous_host):
		previous_host.queue_free()
	return true

func _on_corner_button_pressed(seat: int, player_id: String) -> void:
	if _controller_panel == null:
		return
	var corner_name := "esquina"
	match seat:
		ActivityConfigType.Seat.TOP_LEFT:
			corner_name = "superior izquierda"
		ActivityConfigType.Seat.TOP_RIGHT:
			corner_name = "superior derecha"
		ActivityConfigType.Seat.BOTTOM_LEFT:
			corner_name = "inferior izquierda"
		ActivityConfigType.Seat.BOTTOM_RIGHT:
			corner_name = "inferior derecha"
	var player_name := _host.get_player_display_name(player_id) if _host != null and not player_id.is_empty() else "sin jugador"
	_controller_panel.log_event("Clic aceptado · %s · %s" % [corner_name, player_name])

func _build_config() -> ActivityConfigType:
	var config := ActivityConfigType.new()
	config.activity_id = "consumer-example"
	if _individual_mode:
		var player := PlayerInputType.new()
		player.player_id = "P1"
		player.player_name = ""
		config.set_individual_roster([player])
		var individual_game := MINIGAME_CATALOG.get_individual_level()
		config.definition = _definition(
			str(individual_game.id),
			str(individual_game.title),
			individual_game.scene,
			false
		)
		config.total_rounds = 1
		return config

	var players: Array[PlayerInputType] = []
	var player_data := [["P1", "Ana"], ["P2", "Beto"]]
	if OS.get_cmdline_user_args().has("--cup-showcase"):
		player_data = [["P1", "Ana"], ["P2", "Beto"], ["P3", "Carla"], ["P4", "Diego"]]
	for data in player_data:
		var player := PlayerInputType.new()
		player.player_id = data[0]
		player.player_name = data[1]
		players.append(player)
	config.set_player_roster(players)
	var memorama := MINIGAME_CATALOG.get_cup_game("memorama")
	var race := MINIGAME_CATALOG.get_cup_game("carrera-reacciones")
	var first := _definition(str(memorama.id), str(memorama.title), memorama.scene, bool(memorama.uses_turns))
	var second := _definition(str(race.id), str(race.title), race.scene, bool(race.uses_turns))
	var rounds: Array[MinigameDefinitionType] = [first, second]
	config.rounds = rounds
	config.definition = first
	config.total_rounds = rounds.size()
	return config

func _definition(game_id: String, display_name: String, scene: PackedScene, uses_turns: bool) -> MinigameDefinitionType:
	var definition := MinigameDefinitionType.new()
	definition.game_id = game_id
	definition.display_name = display_name
	definition.scene = scene
	definition.uses_turns = uses_turns
	definition.selected_shared_components = MinigameDefinitionType.ALL_SHARED_COMPONENTS
	definition.status_hud_edge = MinigameDefinitionType.StatusHudEdge.BOTTOM
	definition.uses_lives = true
	definition.starting_lives = 3
	definition.uses_timer = true
	definition.timer_duration_seconds = 120.0
	definition.development_principle = "Prioriza a las personas y respeta las señales."
	return definition

func _run_multiplayer_verification() -> void:
	await get_tree().process_frame
	var first_connector = _host.get_active_connector()
	var first_round = first_connector.get_parent()
	var first_receipt = first_round.submit_internal_scores({"P1": 5, "P2": 2})
	if first_receipt == null or not first_receipt.accepted:
		_fail("The first demo round rejected its mapped result.")
		return
	await _host.round_recap_presented
	var recap_view = _host.get_round_recap_view()
	if recap_view == null or recap_view.get_visible_rows() != ["Ana (J1) | 0 | +4 | 4", "Beto (J2) | 0 | +3 | 3"]:
		_fail("The clean consumer did not receive the shared recap rows.")
		return
	var changed_round := await _wait_for_connector_change(first_connector)
	if not changed_round:
		_fail("The timed recap did not load round two automatically.")
		return
	var second_round = _host.get_active_connector().get_parent()
	var second_receipt = second_round.submit_internal_scores({"P1": 2, "P2": 7})
	if second_receipt == null or not second_receipt.accepted:
		_fail("The second demo round rejected its mapped result.")
		return
	await _host.activity_completed
	await get_tree().process_frame
	var scoreboard = _host.get_accumulated_scores()
	if not _host.is_activity_complete() or scoreboard.get_total("P1").points != 7 or scoreboard.get_total("P2").points != 7:
		_fail("The clean consumer did not complete the two-round score flow.")
		return
	if _result_view == null or _result_view.get_visible_entry_texts().size() != 2:
		_fail("The shared podium view was not created at cup completion.")
		return
	print("PS44_CLEAN_CONSUMER_MULTIPLAYER_GREEN")
	get_tree().quit(0)

func _run_individual_verification() -> void:
	await get_tree().process_frame
	var game = _host.get_active_connector().get_parent()
	var receipt = game.submit_individual_result(true)
	if receipt == null or not receipt.accepted:
		_fail("The individual demo result was rejected.")
		return
	await _host.individual_level_completed
	await get_tree().process_frame
	var result = _host.get_individual_result()
	if result == null or not result.passed or _host.get_accumulated_scores() != null:
		_fail("The clean consumer did not preserve the individual pass result without a scoreboard.")
		return
	if _result_view == null or _result_view.get_visible_text() != "Aprobado":
		_fail("The shared individual result view was not created.")
		return
	print("PS44_CLEAN_CONSUMER_INDIVIDUAL_GREEN")
	get_tree().quit(0)

func _run_visual_showcase() -> void:
	await get_tree().create_timer(1.0).timeout
	var first_connector = _host.get_active_connector()
	var first_receipt = (_host.get_active_connector().get_parent()).submit_internal_scores({"P1": 5, "P2": 2})
	if first_receipt == null or not first_receipt.accepted:
		_fail("The first visual demo result was rejected.")
		return
	var advanced := await _wait_for_connector_change(first_connector)
	if not advanced:
		return
	if not _host.is_activity_complete():
		var second_receipt = (_host.get_active_connector().get_parent()).submit_internal_scores({"P1": 2, "P2": 7})
		if second_receipt == null or not second_receipt.accepted:
			_fail("The second visual demo result was rejected.")

func _run_cup_showcase() -> void:
	await get_tree().process_frame
	await get_tree().process_frame
	await get_tree().create_timer(0.8).timeout
	var first_round = _host.get_active_connector().get_parent() as TemporaryMinigameRound
	var first_receipt = null if first_round == null else first_round.submit_internal_scores({"P1": 9, "P2": 7, "P3": 4, "P4": 4})
	if first_receipt == null or not first_receipt.accepted:
		_fail("Could not submit the first temporary cup round.")
		return
	await _host.round_recap_presented
	var recap = _host.get_round_recap_view()
	if recap == null:
		_fail("The cup recap did not appear after round one.")
		return
	var previous_connector = _host.get_active_connector()
	var changed_round := await _wait_for_connector_change(previous_connector)
	if not changed_round:
		_fail("The timed recap did not load the second temporary round automatically.")
		return
	var second_round = _host.get_active_connector().get_parent() as TemporaryMinigameRound
	var second_receipt = null if second_round == null else second_round.submit_internal_scores({"P1": 3, "P2": 8, "P3": 5, "P4": 1})
	if second_receipt == null or not second_receipt.accepted:
		_fail("Could not submit the second temporary cup round.")
		return
	await _host.activity_completed

func _wait_for_connector_change(previous_connector) -> bool:
	var deadline_msec := Time.get_ticks_msec() + 8000
	while Time.get_ticks_msec() < deadline_msec:
		if _host.get_active_connector() != previous_connector:
			await get_tree().create_timer(0.35).timeout
			return true
		await get_tree().process_frame
	return false

func _run_cancellation_showcase() -> void:
	await get_tree().create_timer(0.8).timeout
	var home = _host.get_home_hold_control()
	home.press_home()
	home.advance_hold(2.0)
	await get_tree().create_timer(0.25).timeout

func _run_individual_result_showcase(passed: bool) -> void:
	await get_tree().process_frame
	var game = _host.get_active_connector().get_parent()
	var receipt = game.submit_individual_result(passed)
	if receipt == null or not receipt.accepted:
		_fail("The individual showcase result was rejected.")

func _on_activity_completed(_scores) -> void:
	if _controller_panel != null:
		_controller_panel.set_activity_running(false)
	_result_view = _host.create_podium_view()
	if _result_view != null:
		_result_view.name = "SharedPodiumView"
		_visual_layer.add_child(_result_view)

func _on_individual_level_completed(_result) -> void:
	if _controller_panel != null:
		_controller_panel.set_activity_running(false)
	_result_view = _host.create_individual_result_view()
	if _result_view != null:
		_result_view.name = "SharedIndividualResultView"
		_visual_layer.add_child(_result_view)

func _on_activity_cancelled() -> void:
	print("CONSUMER_EXAMPLE_ACTIVITY_CANCELLED")
	if _controller_panel != null:
		_controller_panel.set_activity_running(false)
		_controller_panel.log_event("Actividad cancelada; el marco descartó marcador y avance.")
		_controller_panel.set_status_message("Cancelada")

func _on_home_requested() -> void:
	if is_instance_valid(_result_view):
		_result_view.queue_free()
	_result_view = null
	if _controller_panel != null:
		_controller_panel.set_activity_running(false)
		_controller_panel.show_test_page()
		_controller_panel.log_event("Inicio solicitado tras completar la actividad.")
		_controller_panel.set_status_message("Controlador")

func _fail(message: String) -> void:
	push_error("CONSUMER_EXAMPLE_FAIL: " + message)
	get_tree().quit(1)
