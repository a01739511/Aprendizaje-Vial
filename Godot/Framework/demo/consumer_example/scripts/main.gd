extends Node

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInputType = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const MULTIPLAYER_ROUND = preload("res://scenes/MultiplayerRound.tscn")
const INDIVIDUAL_ROUND = preload("res://scenes/IndividualRound.tscn")
const MULTIPLAYER_SHELL = preload("res://addons/vial_minigame_framework/ui/multiplayer_shell.tscn")

var _host: ActivityHostType
var _visual_layer: CanvasLayer
var _shell: Control
var _result_view: Control
var _individual_mode := false

func _ready() -> void:
	_individual_mode = OS.get_cmdline_user_args().has("--verify-individual") or OS.get_cmdline_user_args().has("--individual")
	_host = ActivityHostType.new()
	add_child(_host)
	_host.activity_completed.connect(_on_activity_completed)
	_host.individual_level_completed.connect(_on_individual_level_completed)
	_host.activity_cancelled.connect(_on_activity_cancelled)
	_visual_layer = CanvasLayer.new()
	_visual_layer.layer = 3
	add_child(_visual_layer)
	_shell = MULTIPLAYER_SHELL.instantiate()
	_visual_layer.add_child(_shell)

	var start_result = _host.start_activity(_build_config())
	if not start_result.success:
		_fail("ActivityHost rejected the example setup: " + start_result.message)
		return
	_host.set_shared_shell(_shell)
	_shell.bind_to_host(_host)

	var arguments := OS.get_cmdline_user_args()
	if arguments.has("--verify"):
		call_deferred("_run_multiplayer_verification")
	elif arguments.has("--verify-individual"):
		call_deferred("_run_individual_verification")
	elif arguments.has("--showcase"):
		call_deferred("_run_visual_showcase")
	elif arguments.has("--cancel-demo"):
		call_deferred("_run_cancellation_showcase")

func _build_config() -> ActivityConfigType:
	var config := ActivityConfigType.new()
	config.activity_id = "consumer-example"
	if _individual_mode:
		var player := PlayerInputType.new()
		player.player_id = "P1"
		player.player_name = ""
		config.set_individual_roster([player])
		config.definition = _definition("consumer-individual", INDIVIDUAL_ROUND)
		config.total_rounds = 1
		return config

	var players: Array[PlayerInputType] = []
	for data in [["P1", "Ana"], ["P2", "Beto"]]:
		var player := PlayerInputType.new()
		player.player_id = data[0]
		player.player_name = data[1]
		players.append(player)
	config.set_player_roster(players)
	var first := _definition("consumer-round-one", MULTIPLAYER_ROUND)
	var second := _definition("consumer-round-two", MULTIPLAYER_ROUND)
	var rounds: Array[MinigameDefinitionType] = [first, second]
	config.rounds = rounds
	config.definition = first
	config.total_rounds = rounds.size()
	return config

func _definition(game_id: String, scene: PackedScene) -> MinigameDefinitionType:
	var definition := MinigameDefinitionType.new()
	definition.game_id = game_id
	definition.scene = scene
	definition.uses_turns = false
	return definition

func _run_multiplayer_verification() -> void:
	await get_tree().process_frame
	var first_connector = _host.get_active_connector()
	var first_round = first_connector.get_parent()
	first_round.submit_points(5, 2)
	await get_tree().process_frame
	var recap_view = _host.get_round_recap_view()
	if recap_view == null or recap_view.get_visible_rows() != ["Ana (J1) | 0 | +5 | 5", "Beto (J2) | 0 | +2 | 2"]:
		_fail("The clean consumer did not receive the shared recap rows.")
		return
	recap_view.get_continue_button().pressed.emit()
	await get_tree().process_frame
	await get_tree().process_frame
	if _host.get_active_connector() == first_connector:
		_fail("Continuing the recap did not load round two.")
		return
	var second_round = _host.get_active_connector().get_parent()
	second_round.submit_points(2, 7)
	await get_tree().process_frame
	var scoreboard = _host.get_accumulated_scores()
	if not _host.is_activity_complete() or scoreboard.get_total("P1").points != 7 or scoreboard.get_total("P2").points != 9:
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
	game.submit_result(true)
	await get_tree().process_frame
	var result = _host.get_individual_result()
	if result == null or not result.passed or _host.get_accumulated_scores() != null:
		_fail("The clean consumer did not preserve the individual pass result without a scoreboard.")
		return
	if _result_view == null or _result_view.get_visible_text() != "Nivel aprobado":
		_fail("The shared individual result view was not created.")
		return
	print("PS44_CLEAN_CONSUMER_INDIVIDUAL_GREEN")
	get_tree().quit(0)

func _run_visual_showcase() -> void:
	await get_tree().create_timer(1.0).timeout
	(_host.get_active_connector().get_parent()).submit_points(5, 2)
	await get_tree().create_timer(2.2).timeout
	var recap_view = _host.get_round_recap_view()
	if recap_view != null:
		recap_view.get_continue_button().pressed.emit()
	await get_tree().create_timer(1.0).timeout
	if not _host.is_activity_complete():
		(_host.get_active_connector().get_parent()).submit_points(2, 7)

func _run_cancellation_showcase() -> void:
	await get_tree().create_timer(0.8).timeout
	var home = _host.get_home_hold_control()
	home.press_home()
	home.advance_hold(2.0)
	await get_tree().create_timer(0.25).timeout

func _on_activity_completed(_scores) -> void:
	_result_view = _host.create_podium_view()
	if _result_view != null:
		_result_view.name = "SharedPodiumView"
		_visual_layer.add_child(_result_view)

func _on_individual_level_completed(_result) -> void:
	_result_view = _host.create_individual_result_view()
	if _result_view != null:
		_result_view.name = "SharedIndividualResultView"
		_visual_layer.add_child(_result_view)

func _on_activity_cancelled() -> void:
	print("CONSUMER_EXAMPLE_ACTIVITY_CANCELLED")

func _fail(message: String) -> void:
	push_error("CONSUMER_EXAMPLE_FAIL: " + message)
	get_tree().quit(1)
