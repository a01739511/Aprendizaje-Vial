extends SceneTree

const ControllerType = preload("res://scripts/framework_controller.gd")
const MinigameCatalog = preload("res://scripts/temporary_minigame_catalog.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")

const DEFAULT_PRINCIPLE := "Prioriza a las personas y respeta las señales."

var _failures: Array[String] = []

func _initialize() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var controller := ControllerType.new()
	root.add_child(controller)
	await process_frame

	_check_phase_and_mode_structure(controller)
	_check_setup_inventory(controller)
	_check_runtime_inventory(controller)
	_check_asset_and_icon_controls(controller)
	_check_start_config_options(controller)
	_check_restart_warning(controller)
	_check_responsive_overlay_layout(controller)

	controller.queue_free()
	await process_frame
	if not _failures.is_empty():
		for failure in _failures:
			push_error("PS57_CONTROLLER_ORGANIZATION_FAIL: " + failure)
		quit(1)
		return
	print("PS57_CONTROLLER_ORGANIZATION_GREEN")
	quit(0)

func _check_phase_and_mode_structure(controller: Control) -> void:
	var selector := controller.find_child("ActivityModeSelector", true, false) as Control
	var stages := controller.find_child("ControlStages", true, false) as TabContainer
	_expect(selector != null, "mode selection has its own persistent selector before phase navigation")
	_expect(stages != null, "the controller exposes its named phase navigation")
	if selector == null or stages == null:
		return
	_expect(selector.get_parent() == stages.get_parent(), "mode selector and phase navigation share the controller header flow")
	_expect(selector.get_index() < stages.get_index(), "mode selector precedes configuration specific to the selected mode")
	_expect(stages.get_tab_count() == 3, "setup, gameplay, and notices are grouped into three phases")
	controller.show_test_page()
	_expect(
		stages.current_tab >= 0
		and stages.current_tab < stages.get_tab_count()
		and stages.get_child(stages.current_tab).name == "Partida",
		"demo launch selects the gameplay phase by name"
	)
	var expected_stage_names := ["Configurar", "Partida", "Avisos"]
	for index in mini(stages.get_tab_count(), expected_stage_names.size()):
		_expect(stages.get_child(index).name == expected_stage_names[index], "phase %d is named %s" % [index + 1, expected_stage_names[index]])
	if stages.get_tab_count() > 0:
		var setup_stage := stages.get_child(0)
		_expect(_tree_contains_text(setup_stage, "RONDA · ORDEN"), "catalog and profile options live in the setup phase")
		_expect(_tree_contains_text(setup_stage, "POSICIÓN INICIAL"), "shared component configuration lives in the setup phase")
	if stages.get_tab_count() > 1:
		var gameplay_stage := stages.get_child(1)
		for action in ["+ Puntos", "Siguiente turno", "Cerrar ronda", "Aprobar", "Reprobar", "Pausa", "Seguir", "Reiniciar", "Detener"]:
			_expect(_tree_contains_text(gameplay_stage, action), "gameplay phase retains action: " + action)
	if stages.get_tab_count() > 2:
		_expect(_tree_contains_text(stages.get_child(2), "Enviar"), "manual notice action remains in its own phase")

func _check_setup_inventory(controller: Control) -> void:
	var surfaces := _collect_surface_text(controller)
	for option in [
		"MODO", "Multijugador", "Individual", "JUGADORES", "2", "3", "4", "Equipos",
		"RONDA · ORDEN", "Memorama", "Carrera de Reacciones", "↑", "↓", "PERFILES",
		"Ana", "Beto", "Carla", "Diego", "Nombre", "Avatar", "Textura del personaje",
		"Botón", "Textura del botón de esquina", "Ícono de esquina", "NIVEL INDIVIDUAL", "Personaje",
		"POSICIÓN INICIAL", "Casa", "HUD", "COMPONENTES", "Tarjetas", "Esquinas", "Festejo", "Vidas / tiempo",
		"Casa · Arriba", "Casa · Derecha", "Casa · Abajo", "Casa · Izquierda", "Vidas y tiempo · Arriba", "Vidas y tiempo · Abajo",
		"Principio · Arriba", "Principio · Abajo",
		"Usar en esta ronda", "Iniciar oculto", "TEXTURAS", "Esquina", "RECURSOS", "Vidas", "Tiempo",
		"PRINCIPIO", DEFAULT_PRINCIPLE, "Aviso", "Auto", "Pos."
	]:
		_expect(_surface_contains(surfaces, str(option)), "setup option remains available: " + str(option))

	var rows := _find_catalog_rows(controller)
	var catalog := MinigameCatalog.get_cup_games()
	_expect(rows.size() == catalog.size(), "every cup catalog entry keeps its selection and ordering controls")
	for game in catalog:
		var title := str(game.title)
		var selection := _find_button_containing(controller, title, "Agregar o quitar de la copa")
		_expect(selection != null, "catalog game remains selectable: " + title)
		if selection != null:
			_expect(_button_has_connection(selection, "toggled"), "catalog selection remains wired: " + title)
			var row := selection.get_parent()
			var up := _find_button_in(row, "↑", "Subir en el orden de la copa")
			var down := _find_button_in(row, "↓", "Bajar en el orden de la copa")
			_expect(up != null and down != null, "catalog game keeps both ordering actions: " + title)
			_expect(_button_has_connection(up) and _button_has_connection(down), "catalog ordering actions remain wired: " + title)
	var memorama := _find_button_containing(controller, "Memorama", "Agregar o quitar de la copa")
	var carrera := _find_button_containing(controller, "Carrera de Reacciones", "Agregar o quitar de la copa")
	if memorama != null and carrera != null:
		var move_down := _find_button_in(memorama.get_parent(), "↓", "Bajar en el orden de la copa")
		var move_up := _find_button_in(memorama.get_parent(), "↑", "Subir en el orden de la copa")
		if move_down != null and move_up != null:
			move_down.emit_signal("pressed")
			var swapped = controller.build_default_config()
			_expect(swapped.rounds.size() == 2 and swapped.rounds[0].game_id == "carrera-reacciones", "minigame order action changes the configured round sequence")
			move_up.emit_signal("pressed")
			var restored = controller.build_default_config()
			_expect(restored.rounds.size() == 2 and restored.rounds[0].game_id == "memorama", "minigame order can be restored through its matching action")
		carrera.emit_signal("toggled", false)
		var deselected = controller.build_default_config()
		_expect(deselected.rounds.size() == 1 and deselected.rounds[0].game_id == "memorama", "catalog selection controls which games enter the cup")
		carrera.emit_signal("toggled", true)
		var reselected = controller.build_default_config()
		_expect(reselected.rounds.size() == 2, "catalog selection can restore a game to the cup")

func _check_runtime_inventory(controller: Control) -> void:
	var surfaces := _collect_surface_text(controller)
	for action in [
		"PUNTAJE DE RONDA", "+ Puntos", "Sumar puntos y festejar", "Siguiente turno", "Cerrar ronda",
		"Aprobar", "Reprobar", "COMPONENTES", "mostrar u ocultar", "POSICIÓN EN PARTIDA",
		"Mover casa · Arriba", "Mover casa · Derecha", "Mover casa · Abajo", "Mover casa · Izquierda",
		"Mover vidas y tiempo · Arriba", "Mover vidas y tiempo · Abajo", "VIDAS · TIEMPO",
		"− Vida", "+ Vida", "Pausa", "Seguir", "Reiniciar", "Detener", "Segundos", "Enviar"
	]:
		_expect(_surface_contains(surfaces, str(action)), "runtime action remains available: " + str(action))

	for action in ["+ Puntos", "Siguiente turno", "Cerrar ronda", "Aprobar", "Reprobar", "− Vida", "+ Vida", "Pausa", "Seguir", "Reiniciar", "Detener", "Enviar"]:
		var button := _find_button(controller, str(action))
		_expect(button != null and _button_has_connection(button), "runtime action remains wired: " + str(action))
	var scoring_buttons: Array[Button] = []
	for player_name in ["J1", "J2", "J3", "J4"]:
		var scoring_button := _find_button(controller, str(player_name))
		_expect(scoring_button != null and scoring_button.button_group != null and _button_has_connection(scoring_button), "runtime player selection remains connected: " + str(player_name))
		if scoring_button != null:
			scoring_buttons.append(scoring_button)
	_expect(scoring_buttons.size() == 4, "runtime score controls retain four selectable players")
	if scoring_buttons.size() == 4:
		scoring_buttons[3].emit_signal("pressed")
		_expect(str(controller._selected_player_id) == "P4", "selecting a runtime player updates the point recipient")
	var visibility_controls := _find_buttons_with_tooltip_fragment(controller, "mostrar u ocultar")
	_expect(visibility_controls.size() == 4, "all four shared components keep runtime visibility controls")
	for button in visibility_controls:
		_expect(button.toggle_mode and _button_has_connection(button), "shared component visibility action remains connected: " + button.text)
	var home_controls := _find_buttons_with_tooltip_fragment(controller, "Mover casa ·")
	var hud_controls := _find_buttons_with_tooltip_fragment(controller, "Mover vidas y tiempo ·")
	_expect(home_controls.size() == 4 and hud_controls.size() == 2, "runtime home and HUD position controls retain all supported edges")
	for button in home_controls + hud_controls:
		_expect(_button_has_connection(button), "runtime position action remains connected: " + button.tooltip_text)
	var restart := _find_button(controller, "Iniciar actividad")
	_expect(restart != null and _button_has_connection(restart), "activity start and restart control remains connected")
	_expect(_surface_contains(surfaces, "Inicia la actividad con la configuración seleccionada"), "initial start action remains available")

func _check_asset_and_icon_controls(controller: Control) -> void:
	var icon_buttons: Array[Button] = []
	var player_avatar_count := 0
	var player_corner_texture_count := 0
	var shared_reward_count := 0
	var shared_corner_count := 0
	for button in _find_buttons(controller):
		if button.tooltip_text == "Textura del personaje":
			player_avatar_count += 1
			_expect(_button_has_connection(button), "avatar picker remains connected")
		if button.tooltip_text == "Textura del personaje individual":
			_expect(_button_has_connection(button), "avatar picker remains connected")
		if button.tooltip_text == "Textura del botón de esquina":
			player_corner_texture_count += 1
			_expect(_button_has_connection(button), "corner texture picker remains connected")
		if button.tooltip_text.begins_with("Ícono de esquina:"):
			icon_buttons.append(button)
			_expect(_button_has_connection(button), "corner action icon remains cycleable")
		if button.text == "Festejo" and button.tooltip_text == "Textura compartida de festejo":
			shared_reward_count += 1
			_expect(_button_has_connection(button), "shared reward texture picker remains connected")
		if button.text == "Esquina" and button.tooltip_text == "Textura compartida de los botones de esquina":
			shared_corner_count += 1
			_expect(_button_has_connection(button), "shared corner texture picker remains connected")
	_expect(player_avatar_count == 4, "each player profile keeps a configurable avatar texture")
	_expect(player_corner_texture_count == 4, "each player profile keeps a configurable corner texture")
	_expect(shared_reward_count == 1 and shared_corner_count == 1, "shared reward and corner texture options remain available")
	_expect(icon_buttons.size() == 4, "each player keeps a configurable corner action icon")
	for button in icon_buttons:
		var cycle_values: Array[String] = [button.tooltip_text]
		for _step in 5:
			button.emit_signal("pressed")
			cycle_values.append(button.tooltip_text)
		for icon_name in ["Personas", "Equipos", "Rondas", "Siguiente", "Sin ícono"]:
			_expect(_array_contains_substring(cycle_values, icon_name), "corner icon cycle retains option: " + icon_name)
	var file_dialogs: Array[FileDialog] = []
	for node in _all_nodes(controller):
		if node is FileDialog:
			file_dialogs.append(node)
	_expect(file_dialogs.size() == 2, "player and corner textures keep separate file dialogs")
	for dialog in file_dialogs:
		_expect(dialog.file_mode == FileDialog.FILE_MODE_OPEN_FILE and dialog.access == FileDialog.ACCESS_FILESYSTEM, "texture file dialog still selects a local image")
		_expect(not dialog.filters.is_empty() and str(dialog.filters[0]).contains("*.png") and str(dialog.filters[0]).contains("*.webp"), "texture picker retains supported raster image formats")

func _check_start_config_options(controller: Control) -> void:
	var mode_buttons := _find_buttons_with_text(controller, "Individual")
	var multiplayer_buttons := _find_buttons_with_text(controller, "Multijugador")
	_expect(not mode_buttons.is_empty() and not multiplayer_buttons.is_empty(), "both activity modes remain selectable")
	if mode_buttons.is_empty() or multiplayer_buttons.is_empty():
		return
	mode_buttons[0].emit_signal("pressed")
	var individual_config = controller.build_default_config()
	_expect(individual_config.is_individual_mode(), "individual mode still produces individual activity configuration")
	_expect(individual_config.player_inputs.size() == 1, "individual activity retains one player")
	_expect(individual_config.rounds.size() == 1 and individual_config.rounds[0].game_id == str(MinigameCatalog.get_individual_level().id), "individual level selection remains configured")

	multiplayer_buttons[0].emit_signal("pressed")
	for count in [2, 3, 4]:
		var count_button := _find_button(controller, str(count), "%d jugadores" % count)
		_expect(count_button != null and _button_has_connection(count_button), "%d-player option remains selectable" % count)
		if count_button != null:
			count_button.emit_signal("pressed")
			var count_config = controller.build_default_config()
			_expect(count_config.player_inputs.size() == count, "%d-player option configures the matching roster" % count)
	var team_toggle := _find_button(controller, "Equipos") as CheckButton
	_expect(team_toggle != null, "team option remains available")
	if team_toggle != null:
		team_toggle.button_pressed = true
	var multiplayer_config = controller.build_default_config()
	_expect(not multiplayer_config.is_individual_mode(), "multiplayer mode remains the selected mode")
	_expect(multiplayer_config.player_inputs.size() == 4 and multiplayer_config.team_mode, "four-player teams remain configurable")
	_expect(multiplayer_config.player_inputs[0].player_name == "Ana" and multiplayer_config.player_inputs[3].player_name == "Diego", "roster profile names remain part of activity configuration")
	_expect(multiplayer_config.rounds.size() == 2, "selected cup minigame catalog remains configurable")
	if multiplayer_config.rounds.size() == 2:
		_expect(multiplayer_config.rounds[0].game_id == "memorama" and multiplayer_config.rounds[1].game_id == "carrera-reacciones", "selected minigame order is preserved")
		var definition = multiplayer_config.rounds[0]
		_expect(definition.home_edge == MinigameDefinitionType.HomeEdge.TOP, "initial home position is part of round configuration")
		_expect(definition.status_hud_edge == MinigameDefinitionType.StatusHudEdge.BOTTOM, "initial HUD position is part of round configuration")
		_expect(definition.uses_lives and definition.starting_lives == 3, "initial lives setting is part of round configuration")
		_expect(definition.uses_timer and definition.timer_duration_seconds == 120.0, "initial timer setting is part of round configuration")
		_expect(definition.uses_development_notifications and definition.development_principle == DEFAULT_PRINCIPLE, "principle and notices remain part of round configuration")
		_expect(definition.selected_shared_components == MinigameDefinitionType.ALL_SHARED_COMPONENTS, "shared components remain selectable for the initial round")
		_expect(definition.initially_hidden_shared_components == 0, "initial visibility choices remain explicit in round configuration")

	var home_right := _find_button_with_tooltip(controller, "Casa · Derecha")
	var hud_top := _find_button_with_tooltip(controller, "Vidas y tiempo · Arriba")
	var notice_bottom := _find_button_with_tooltip(controller, "Principio · Abajo")
	_expect(home_right != null and hud_top != null and notice_bottom != null, "initial home, HUD, and notice positions remain directly selectable")
	if home_right != null and hud_top != null and notice_bottom != null:
		home_right.emit_signal("pressed")
		hud_top.emit_signal("pressed")
		notice_bottom.emit_signal("pressed")
		var moved_config = controller.build_default_config()
		_expect(moved_config.rounds[0].home_edge == MinigameDefinitionType.HomeEdge.RIGHT, "initial home position change reaches round configuration")
		_expect(moved_config.rounds[0].status_hud_edge == MinigameDefinitionType.StatusHudEdge.TOP, "initial HUD position change reaches round configuration")
		_expect(moved_config.rounds[0].development_notification_edge == MinigameDefinitionType.DevelopmentNotificationEdge.BOTTOM, "initial notice position change reaches round configuration")

func _check_restart_warning(controller: Control) -> void:
	controller.set_activity_running(true, false)
	var restart := _find_button(controller, "Reiniciar copa")
	_expect(restart != null and _surface_contains([restart.tooltip_text], "descarta el avance actual"), "restarting an active cup keeps its visible discard warning")
	controller.set_activity_running(true, true)
	_expect(_find_button(controller, "Reiniciar nivel") != null, "individual activity keeps its restart control")
	controller.set_activity_running(false)

func _check_responsive_overlay_layout(controller: Control) -> void:
	var panel := controller.find_child("ControllerPanel", true, false) as Control
	_expect(panel != null, "controller panel exists for viewport layout checks")
	if panel == null:
		return
	controller.call("_layout_panel", Vector2(1280.0, 800.0))
	_expect(absf(panel.position.x - 280.0) < 0.1 and absf(panel.position.y - 196.0) < 0.1, "tablet controller remains centered at its established size")
	controller.call("_layout_panel", Vector2(844.0, 390.0))
	var mobile_rect := Rect2(panel.position, panel.size)
	_expect(
		mobile_rect.position.x >= 140.0
		and mobile_rect.end.x <= 704.0
		and mobile_rect.position.y >= 80.0
		and mobile_rect.end.y <= 310.0,
		"mobile controller keeps its controls between framework overlays: %s" % mobile_rect
	)

func _expect(condition: bool, message: String) -> void:
	if not condition:
		_failures.append(message)

func _collect_surface_text(node: Node) -> Array[String]:
	var values: Array[String] = []
	_collect_surface_text_into(node, values)
	return values

func _collect_surface_text_into(node: Node, values: Array[String]) -> void:
	if node is Button:
		values.append(node.text)
		values.append(node.tooltip_text)
	elif node is Label:
		values.append(node.text)
	elif node is LineEdit:
		values.append(node.text)
		values.append(node.placeholder_text)
	elif node is TextEdit:
		values.append(node.text)
	for child in node.get_children():
		_collect_surface_text_into(child, values)

func _surface_contains(values: Array[String], expected: String) -> bool:
	for value in values:
		if value.contains(expected):
			return true
	return false

func _tree_contains_text(node: Node, expected: String) -> bool:
	return _surface_contains(_collect_surface_text(node), expected)

func _find_buttons(node: Node) -> Array[Button]:
	var buttons: Array[Button] = []
	_collect_buttons(node, buttons)
	return buttons

func _collect_buttons(node: Node, buttons: Array[Button]) -> void:
	if node is Button:
		buttons.append(node)
	for child in node.get_children():
		_collect_buttons(child, buttons)

func _find_button(node: Node, text: String, tooltip_fragment: String = "") -> Button:
	for button in _find_buttons(node):
		if button.text == text and (tooltip_fragment.is_empty() or button.tooltip_text.contains(tooltip_fragment)):
			return button
	return null

func _find_button_containing(node: Node, text_fragment: String, tooltip_fragment: String = "") -> Button:
	for button in _find_buttons(node):
		if button.text.contains(text_fragment) and (tooltip_fragment.is_empty() or button.tooltip_text.contains(tooltip_fragment)):
			return button
	return null

func _find_button_in(node: Node, text: String, tooltip_fragment: String) -> Button:
	return _find_button(node, text, tooltip_fragment)

func _find_buttons_with_text(node: Node, text: String) -> Array[Button]:
	var matches: Array[Button] = []
	for button in _find_buttons(node):
		if button.text == text:
			matches.append(button)
	return matches

func _find_buttons_with_tooltip_fragment(node: Node, fragment: String) -> Array[Button]:
	var matches: Array[Button] = []
	for button in _find_buttons(node):
		if button.tooltip_text.contains(fragment):
			matches.append(button)
	return matches

func _find_button_with_tooltip(node: Node, tooltip: String) -> Button:
	for button in _find_buttons(node):
		if button.tooltip_text == tooltip:
			return button
	return null

func _find_catalog_rows(node: Node) -> Array[Node]:
	var rows: Array[Node] = []
	for button in _find_buttons(node):
		if button.tooltip_text == "Agregar o quitar de la copa":
			rows.append(button.get_parent())
	return rows

func _button_has_connection(button: Button, signal_name: String = "pressed") -> bool:
	return not button.get_signal_connection_list(signal_name).is_empty()

func _array_contains_substring(values: Array[String], fragment: String) -> bool:
	for value in values:
		if value.contains(fragment):
			return true
	return false

func _all_nodes(node: Node) -> Array[Node]:
	var nodes: Array[Node] = [node]
	for child in node.get_children():
		nodes.append_array(_all_nodes(child))
	return nodes
