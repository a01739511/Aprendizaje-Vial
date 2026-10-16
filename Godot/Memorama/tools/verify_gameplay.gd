extends SceneTree

signal activity_completion_wait_finished

const HOST_SCENE := preload("res://scenes/MemoramaHost.tscn")
const RewardAssignmentType = preload("res://addons/vial_minigame_framework/core/models/reward_assignment.gd")

var _activity_completed_count := 0
var _reward_assignments: Array[RewardAssignmentType] = []

func _initialize() -> void:
	call_deferred("_run")

func _run() -> void:
	var host_shell = HOST_SCENE.instantiate()
	root.add_child(host_shell)
	var framework_host = host_shell.get_activity_host()
	framework_host.activity_completed.connect(_on_activity_completed)
	framework_host.reward_points_assigned.connect(_on_reward_points_assigned)
	var names: Array[String] = ["Ana", "Beto", "Caro", "Dani"]
	var started = host_shell.start_game(4, true, names)
	if not _check(started.success, "Host debe iniciar la ronda de Memorama"):
		return
	await process_frame
	var game = host_shell.get_active_minigame()
	var connector = framework_host.get_active_connector()
	var shell = host_shell.get_shared_shell()
	if not _check(game != null and connector != null and shell != null, "Memorama debe recibir Host, conector y shell compartido"):
		return
	if not _check(game.get_card_count() == 20, "El tablero debe conservar veinte cartas"):
		return
	if not _check(shell.get_player_card_ids().size() == 4, "El shell compartido debe mostrar cuatro perfiles"):
		return
	if not _check(_cards_have_no_score_display(shell), "Los perfiles deben ocultar el puntaje durante la partida"):
		return
	if not _check(connector.has_method("notify_points_awarded"), "El conector debe exponer la animación de puntos al minijuego"):
		return
	var cards: Array = game.get("_cards")
	var pairs: Dictionary = {}
	for card in cards:
		var definition_id: String = card.definition_id()
		var kind: String = card.card_kind()
		if not pairs.has(definition_id):
			pairs[definition_id] = {}
		pairs[definition_id][kind] = card
	if not _check(pairs.size() == 10, "El mazo debe contener diez definiciones distintas"):
		return
	var definitions: Array = pairs.keys()
	var mismatch_a = pairs[definitions[0]]["definition"]
	var mismatch_b = pairs[definitions[1]]["definition"]
	mismatch_a.emit_signal("pressed")
	mismatch_b.emit_signal("pressed")
	await create_timer(1.8).timeout
	if not _check(not mismatch_a.is_revealed() and not mismatch_b.is_revealed(), "Las cartas distintas deben ocultarse"):
		return
	if not _check(framework_host.get_active_player_id() == "P2", "Un error debe pasar el turno al siguiente jugador"):
		return
	for definition_id in definitions:
		pairs[definition_id]["definition"].emit_signal("pressed")
		pairs[definition_id]["icon"].emit_signal("pressed")
		await create_timer(0.5).timeout
	if not _check(game.get("_pairs_found") == 10, "La partida debe resolver las diez parejas; resolvió %d" % int(game.get("_pairs_found"))):
		return
	if not await _wait_for_activity_completion(10.0):
		_check(false, "ActivityHost debe emitir activity_completed dentro de 10 segundos")
		return
	if not _check(_activity_completed_count == 1 and framework_host.is_activity_complete(), "La partida debe cerrar una vez mediante ActivityHost"):
		return
	var totals = framework_host.get_accumulated_scores()
	if not _check(totals.get_total("TEAM_LEFT").points == 4 and totals.get_total("TEAM_RIGHT").points == 3, "El minijuego debe traducir el resultado a puntos finales de copa 4–1"):
		return
	if not _check(_cards_have_no_score_display(shell), "Los perfiles no deben mostrar recompensas como marcador durante la ronda"):
		return
	if not _check(_reward_assignments.size() == 10, "Cada pareja debe activar una animación compartida de puntos"):
		return
	for assignment in _reward_assignments:
		if not _check(assignment.player_id == "P2" and assignment.points == 1 and assignment.character_texture != null, "El efecto debe usar al jugador activo y su textura"):
			return
	await process_frame
	var result_view = host_shell.get_result_view()
	if not _check(
		result_view != null
		and result_view.has_method("get_visible_entry_texts")
		and result_view.get_visible_entry_texts().size() == 2,
		"El podio compartido debe presentar los puntos oficiales de los equipos"
	):
		return
	print("GAMEPLAY_OK players=4 teams=columns cards=20 pairs=10 next_turn=P2 cup_points=TEAM_LEFT:4,TEAM_RIGHT:3 in_round_rewards=10")
	quit(0)

func _cards_have_no_score_display(shell: Node) -> bool:
	for player_id in shell.get_player_card_ids():
		var card = shell.get_player_card(player_id)
		if card == null or card.get_node_or_null("ProfileContent/Points") != null or card.has_method("get_points") or card.has_method("set_points"):
			return false
	return not shell.has_method("set_player_points")

func _on_activity_completed(_scores) -> void:
	_activity_completed_count += 1
	activity_completion_wait_finished.emit()

func _wait_for_activity_completion(timeout_seconds: float) -> bool:
	if _activity_completed_count > 0:
		return _activity_completed_count == 1
	var timeout_timer := create_timer(timeout_seconds)
	timeout_timer.timeout.connect(_on_activity_completion_timeout)
	await activity_completion_wait_finished
	return _activity_completed_count == 1

func _on_activity_completion_timeout() -> void:
	activity_completion_wait_finished.emit()

func _on_reward_points_assigned(assignment: RewardAssignmentType) -> void:
	_reward_assignments.append(assignment)

func _check(condition: bool, message: String) -> bool:
	if condition:
		return true
	push_error("GAMEPLAY_CHECK_FAILED: " + message)
	quit(1)
	return false
