extends Control
class_name FrameworkControllerPanel

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const MinigameDefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const PlayerInputType = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const IndividualLevelResultType = preload("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")
const DemoRoundEvaluatorType = preload("res://scripts/demo_round_evaluator.gd")
const MINIGAME_CATALOG = preload("res://scripts/temporary_minigame_catalog.gd")
const DEFAULT_REWARD_CHARACTER: Texture2D = preload("res://assets/art/characters/policia.png")
const CORNER_ACTION_ICON_TEXTURES: Array[Texture2D] = [
	preload("res://addons/vial_minigame_framework/ui/assets/corner_icons/corner_icon_players.svg"),
	preload("res://addons/vial_minigame_framework/ui/assets/corner_icons/corner_icon_teams.svg"),
	preload("res://addons/vial_minigame_framework/ui/assets/corner_icons/corner_icon_rounds.svg"),
	preload("res://addons/vial_minigame_framework/ui/assets/corner_icons/corner_icon_next.svg"),
]
const CORNER_ACTION_ICON_NAMES := ["Personas", "Equipos", "Rondas", "Siguiente"]

signal activity_start_requested(config)

const PLAYER_NAMES := ["Ana", "Beto", "Carla", "Diego"]
const DEFAULT_PRINCIPLE := "Prioriza a las personas y respeta las señales."
const TABLET_PREVIEW_SIZE := Vector2i(1280, 800)
const MOBILE_PREVIEW_SIZE := Vector2i(844, 390)
const SHARED_COMPONENT_OPTIONS := [
	[MinigameDefinitionType.SharedComponent.PLAYER_CARDS, "Tarjetas de jugador"],
	[MinigameDefinitionType.SharedComponent.CORNER_ACTIONS, "Botones de esquina"],
	[MinigameDefinitionType.SharedComponent.REWARD_CHARACTERS, "Festejo de puntos"],
	[MinigameDefinitionType.SharedComponent.STATUS_HUD, "HUD de vidas y tiempo"],
]

var _panel: PanelContainer
var _tabs: TabContainer
var _tablet_view_button: Button
var _mobile_view_button: Button
var _setup_page: Control
var _mode_buttons: Array[Button] = []
var _selected_mode: int = ActivityConfigType.Mode.MULTIPLAYER
var _multiplayer_section: VBoxContainer
var _individual_section: VBoxContainer
var _selected_game_ids: Array[String] = ["memorama", "carrera-reacciones"]
var _game_list_container: VBoxContainer
var _minigame_count_label: Label
var _minigame_rows: Dictionary = {}
var _player_count_buttons: Array[Button] = []
var _selected_player_count := 2
var _team_toggle: CheckButton
var _individual_avatar_button: Button
var _initial_home_edge: int = MinigameDefinitionType.HomeEdge.TOP
var _initial_hud_edge: int = MinigameDefinitionType.StatusHudEdge.BOTTOM
var _initial_development_notification_edge: int = MinigameDefinitionType.DevelopmentNotificationEdge.TOP
var _current_home_edge: int = MinigameDefinitionType.HomeEdge.TOP
var _current_hud_edge: int = MinigameDefinitionType.StatusHudEdge.BOTTOM
var _home_edge_buttons: Array[Button] = []
var _hud_edge_buttons: Array[Button] = []
var _component_selected_options: Dictionary = {}
var _component_hidden_options: Dictionary = {}
var _lives_toggle: CheckButton
var _lives_count: SpinBox
var _timer_toggle: CheckButton
var _timer_seconds: SpinBox
var _principle: TextEdit
var _development_notifications_toggle: CheckButton
var _auto_principle_toggle: CheckButton
var _development_notification_edge_buttons: Array[Button] = []
var _activity_button: Button
var _name_inputs: Array[LineEdit] = []
var _avatar_buttons: Array[Button] = []
var _corner_texture_buttons: Array[Button] = []
var _corner_icon_buttons: Array[Button] = []
var _corner_icon_indices: Array[int] = [0, 1, 2, 3]
var _avatar_paths: Array[String] = ["", "", "", ""]
var _corner_texture_paths: Array[String] = ["", "", "", ""]
var _shared_avatar_path := ""
var _shared_corner_texture_path := ""
var _file_dialog: FileDialog
var _file_dialog_player := -2
var _corner_texture_file_dialog: FileDialog
var _corner_file_dialog_player := -2
var _shared_corner_texture_button: Button
var _shared_avatar_button: Button
var _status_label: Label

var _host: ActivityHostType
var _connector
var _round_context
var _round_scores: Dictionary = {}
var _game_tab: VBoxContainer
var _notice_tab: VBoxContainer
var _scoring_player_buttons: Array[Button] = []
var _scoring_player_group: ButtonGroup
var _selected_player_id := ""
var _point_amount: SpinBox
var _award_button: Button
var _turn_button: Button
var _complete_round_button: Button
var _approve_button: Button
var _fail_button: Button
var _score_label: Label
var _activity_summary: Label
var _active_player_label: Label
var _life_status_label: Label
var _timer_status_label: Label
var _lose_life_button: Button
var _restore_life_button: Button
var _pause_timer_button: Button
var _resume_timer_button: Button
var _reset_timer_button: Button
var _stop_timer_button: Button
var _notice_text: TextEdit
var _notice_duration: SpinBox
var _component_visibility_buttons: Dictionary = {}
var _home_position_buttons: Array[Button] = []
var _status_hud_position_buttons: Array[Button] = []
var _component_visibility_state: Dictionary = {}
var _event_log: Label
var _events: Array[String] = []

func _ready() -> void:
	mouse_filter = Control.MOUSE_FILTER_IGNORE
	set_anchors_preset(Control.PRESET_FULL_RECT)
	_build_panel()
	_build_file_dialog()
	_build_corner_texture_file_dialog()
	_on_mode_changed(0)
	_on_player_count_changed(4)
	var viewport := get_viewport()
	if viewport != null and not viewport.size_changed.is_connected(_layout_panel):
		viewport.size_changed.connect(_layout_panel)
	_layout_panel()

func build_default_config() -> ActivityConfigType:
	return _build_config()

func set_initial_mode(individual: bool) -> void:
	if not individual:
		return
	_mode_buttons[ActivityConfigType.Mode.INDIVIDUAL].button_pressed = true
	_on_mode_changed(1)

func bind_to_host(host: ActivityHostType) -> void:
	if is_instance_valid(_host) and _host != host and _host.active_connector_changed.is_connected(_on_active_connector_changed):
		_host.active_connector_changed.disconnect(_on_active_connector_changed)
	_host = host
	_events.clear()
	if _event_log != null:
		_event_log.text = ""
	if not _host.active_connector_changed.is_connected(_on_active_connector_changed):
		_host.active_connector_changed.connect(_on_active_connector_changed)
	_bind_connector(_host.get_active_connector())
	_refresh_runtime()
	set_activity_running(true, _host.is_individual_activity())

func set_activity_running(running: bool, individual: bool = false) -> void:
	if _activity_button == null:
		return
	_activity_button.text = ("Reiniciar nivel" if individual else "Reiniciar copa") if running else "Iniciar actividad"
	_activity_button.tooltip_text = (
		"Reinicia desde el inicio y descarta el avance actual"
		if running
		else "Inicia la actividad con la configuración seleccionada"
	)
	if running:
		_activity_button.add_theme_stylebox_override("normal", _button_style(Color("#db191b")))
		_activity_button.add_theme_stylebox_override("hover", _button_style(Color("#ed3336")))
		_activity_button.add_theme_stylebox_override("pressed", _button_style(Color("#b51619")))
		_activity_button.add_theme_color_override("font_color", Color.WHITE)
		_activity_button.add_theme_color_override("font_hover_color", Color.WHITE)
		_activity_button.add_theme_color_override("font_pressed_color", Color.WHITE)
	else:
		_activity_button.remove_theme_stylebox_override("normal")
		_activity_button.remove_theme_stylebox_override("hover")
		_activity_button.remove_theme_stylebox_override("pressed")
		_activity_button.remove_theme_color_override("font_color")
		_activity_button.remove_theme_color_override("font_hover_color")
		_activity_button.remove_theme_color_override("font_pressed_color")

func show_test_page() -> void:
	if _tabs == null:
		return
	for index in _tabs.get_tab_count():
		if _tabs.get_child(index).name == "Partida":
			_tabs.current_tab = index
			return

func log_event(message: String) -> void:
	_events.push_front(message)
	while _events.size() > 6:
		_events.pop_back()
	if _event_log != null:
		_event_log.text = "\n".join(_events)

func set_status_message(message: String) -> void:
	if _status_label != null:
		_status_label.text = message
		_status_label.visible = not message.is_empty()

func _build_panel() -> void:
	_panel = PanelContainer.new()
	_panel.name = "ControllerPanel"
	_panel.set_anchors_preset(Control.PRESET_CENTER)
	_panel.mouse_filter = Control.MOUSE_FILTER_STOP
	_panel.clip_contents = true
	var panel_style := StyleBoxFlat.new()
	panel_style.bg_color = Color("#211d38")
	panel_style.border_color = Color("#7756b7")
	panel_style.set_border_width_all(2)
	panel_style.set_corner_radius_all(16)
	panel_style.content_margin_left = 10.0
	panel_style.content_margin_top = 8.0
	panel_style.content_margin_right = 10.0
	panel_style.content_margin_bottom = 8.0
	_panel.add_theme_stylebox_override("panel", panel_style)
	add_child(_panel)

	var content := VBoxContainer.new()
	content.add_theme_constant_override("separation", 4)
	_panel.add_child(content)
	var header_row := HBoxContainer.new()
	header_row.add_theme_constant_override("separation", 6)
	content.add_child(header_row)
	var header := Label.new()
	header.text = "Controlador"
	header.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	header.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	header.add_theme_font_size_override("font_size", 18)
	header_row.add_child(header)
	_add_view_preset_controls(header_row)
	content.add_child(_build_mode_selector())

	_tabs = TabContainer.new()
	_tabs.name = "ControlStages"
	_tabs.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_tabs.size_flags_vertical = Control.SIZE_EXPAND_FILL
	content.add_child(_tabs)
	_setup_page = _build_setup_tab()
	_tabs.add_child(_setup_page)
	_game_tab = _build_game_tab()
	_tabs.add_child(_wrap_in_scroll(_game_tab))
	_notice_tab = _build_notice_tab()
	_tabs.add_child(_wrap_in_scroll(_notice_tab))
	_activity_button = _make_button("Iniciar actividad")
	_activity_button.tooltip_text = "Inicia la actividad con la configuración seleccionada"
	_activity_button.pressed.connect(_on_apply_activity_pressed)
	content.add_child(_activity_button)
	_status_label = Label.new()
	_status_label.text = ""
	_status_label.visible = false
	_status_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	_status_label.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_status_label.custom_minimum_size.y = 16.0
	_status_label.add_theme_font_size_override("font_size", 11)
	_status_label.add_theme_color_override("font_color", Color("#c9a6ff"))
	content.add_child(_status_label)

func _add_view_preset_controls(parent: Control) -> void:
	var row := HBoxContainer.new()
	row.add_theme_constant_override("separation", 4)
	parent.add_child(row)
	var group := ButtonGroup.new()
	_tablet_view_button = Button.new()
	_tablet_view_button.text = "Tablet"
	_tablet_view_button.tooltip_text = "1280 × 800"
	_tablet_view_button.custom_minimum_size = Vector2(68.0, 30.0)
	_tablet_view_button.toggle_mode = true
	_tablet_view_button.button_group = group
	_tablet_view_button.button_pressed = true
	_tablet_view_button.pressed.connect(_apply_view_preset.bind(TABLET_PREVIEW_SIZE, "Tablet"))
	row.add_child(_tablet_view_button)
	_mobile_view_button = Button.new()
	_mobile_view_button.text = "Móvil"
	_mobile_view_button.tooltip_text = "844 × 390"
	_mobile_view_button.custom_minimum_size = Vector2(68.0, 30.0)
	_mobile_view_button.toggle_mode = true
	_mobile_view_button.button_group = group
	_mobile_view_button.pressed.connect(_apply_view_preset.bind(MOBILE_PREVIEW_SIZE, "Móvil"))
	row.add_child(_mobile_view_button)

func _apply_view_preset(requested_size: Vector2i, preset_name: String) -> void:
	var screen := DisplayServer.window_get_current_screen()
	var screen_origin := DisplayServer.screen_get_position(screen)
	var screen_size := DisplayServer.screen_get_size(screen)
	var max_window_size := Vector2i(maxi(320, screen_size.x - 32), maxi(240, screen_size.y - 64))
	var actual_size := Vector2i(
		mini(requested_size.x, max_window_size.x),
		mini(requested_size.y, max_window_size.y)
	)
	var main_window := get_window()
	if main_window != null:
		main_window.content_scale_size = actual_size
	DisplayServer.window_set_size(actual_size)
	DisplayServer.window_set_position(screen_origin + (screen_size - actual_size) / 2)
	if actual_size == requested_size:
		set_status_message("%s · %d × %d" % [preset_name, actual_size.x, actual_size.y])
	else:
		set_status_message("%s · %d × %d" % [preset_name, actual_size.x, actual_size.y])

func _build_mode_selector() -> HBoxContainer:
	var selector := HBoxContainer.new()
	selector.name = "ActivityModeSelector"
	selector.add_theme_constant_override("separation", 5)
	selector.add_child(_make_small_label("MODO"))
	var mode_group := ButtonGroup.new()
	_mode_buttons.clear()
	for mode_data in [[ActivityConfigType.Mode.MULTIPLAYER, "Multijugador"], [ActivityConfigType.Mode.INDIVIDUAL, "Individual"]]:
		var mode_button := _make_segment_button(selector, str(mode_data[1]), "", int(mode_data[0]), mode_group, _on_mode_changed, _selected_mode)
		mode_button.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		mode_button.custom_minimum_size.y = 30.0
		_mode_buttons.append(mode_button)
	return selector

func _build_setup_tab() -> Control:
	var page := Control.new()
	page.name = "Configurar"
	var scroll := ScrollContainer.new()
	scroll.set_anchors_preset(Control.PRESET_FULL_RECT)
	scroll.horizontal_scroll_mode = ScrollContainer.SCROLL_MODE_DISABLED
	page.add_child(scroll)
	var body := VBoxContainer.new()
	body.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	body.add_theme_constant_override("separation", 4)
	scroll.add_child(body)

	_multiplayer_section = _make_section(body, "COPA MULTIJUGADOR")
	_multiplayer_section.add_theme_constant_override("separation", 4)
	var multiplayer_options := HBoxContainer.new()
	multiplayer_options.add_theme_constant_override("separation", 4)
	_multiplayer_section.add_child(multiplayer_options)
	multiplayer_options.add_child(_make_small_label("JUGADORES"))
	var player_count_group := ButtonGroup.new()
	_player_count_buttons.clear()
	for count in [2, 3, 4]:
		var count_button := _make_segment_button(multiplayer_options, str(count), "%d jugadores" % count, count, player_count_group, _on_player_count_selected, _selected_player_count)
		count_button.custom_minimum_size = Vector2(34.0, 28.0)
		_player_count_buttons.append(count_button)
	_team_toggle = CheckButton.new()
	_team_toggle.text = "Equipos"
	_team_toggle.tooltip_text = "Jugadores de la misma columna forman equipo"
	multiplayer_options.add_child(_team_toggle)

	var setup_columns := HBoxContainer.new()
	setup_columns.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	setup_columns.add_theme_constant_override("separation", 10)
	_multiplayer_section.add_child(setup_columns)
	var rounds_section := _make_section(setup_columns, "RONDA · ORDEN")
	rounds_section.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	var rounds_header := HBoxContainer.new()
	rounds_header.add_theme_constant_override("separation", 4)
	rounds_section.add_child(rounds_header)
	_minigame_count_label = _make_small_label("")
	_minigame_count_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_RIGHT
	_minigame_count_label.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	rounds_header.add_child(_minigame_count_label)
	_game_list_container = VBoxContainer.new()
	_game_list_container.add_theme_constant_override("separation", 2)
	rounds_section.add_child(_game_list_container)
	_minigame_rows.clear()
	for game in MINIGAME_CATALOG.get_cup_games():
		var game_id := str(game.id)
		var row := HBoxContainer.new()
		row.add_theme_constant_override("separation", 2)
		var selected_toggle := CheckButton.new()
		selected_toggle.text = str(game.title)
		selected_toggle.button_pressed = _selected_game_ids.has(game_id)
		selected_toggle.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		selected_toggle.custom_minimum_size.y = 28.0
		selected_toggle.tooltip_text = "Agregar o quitar de la copa"
		selected_toggle.toggled.connect(_on_catalog_game_toggled.bind(game_id))
		row.add_child(selected_toggle)
		var move_up := _make_button("↑")
		move_up.custom_minimum_size = Vector2(26.0, 28.0)
		move_up.tooltip_text = "Subir en el orden de la copa"
		move_up.pressed.connect(_move_catalog_game.bind(game_id, -1))
		row.add_child(move_up)
		var move_down := _make_button("↓")
		move_down.custom_minimum_size = Vector2(26.0, 28.0)
		move_down.tooltip_text = "Bajar en el orden de la copa"
		move_down.pressed.connect(_move_catalog_game.bind(game_id, 1))
		row.add_child(move_down)
		_game_list_container.add_child(row)
		_minigame_rows[game_id] = {"row": row, "toggle": selected_toggle, "up": move_up, "down": move_down}
	_update_minigame_rows()

	var names_section := _make_section(setup_columns, "PERFILES")
	names_section.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	var player_summary := _make_small_label("Nombre · personaje · botón · acción")
	player_summary.add_theme_color_override("font_color", Color("#a89dbb"))
	names_section.add_child(player_summary)
	var names_grid := GridContainer.new()
	names_grid.columns = 1
	names_grid.add_theme_constant_override("h_separation", 2)
	names_grid.add_theme_constant_override("v_separation", 1)
	names_section.add_child(names_grid)
	_name_inputs.clear()
	_avatar_buttons.clear()
	_corner_texture_buttons.clear()
	_corner_icon_buttons.clear()
	for index in 4:
		var row := HBoxContainer.new()
		row.add_theme_constant_override("separation", 2)
		var player_label := _make_small_label("J%d" % (index + 1))
		player_label.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
		row.add_child(player_label)
		var name_input := LineEdit.new()
		name_input.text = PLAYER_NAMES[index]
		name_input.placeholder_text = "Nombre"
		name_input.custom_minimum_size = Vector2(64.0, 28.0)
		name_input.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		row.add_child(name_input)
		_name_inputs.append(name_input)
		var avatar_button := Button.new()
		avatar_button.text = "Avatar"
		avatar_button.tooltip_text = "Textura del personaje"
		avatar_button.custom_minimum_size = Vector2(45.0, 28.0)
		avatar_button.pressed.connect(_choose_player_avatar.bind(index))
		row.add_child(avatar_button)
		_avatar_buttons.append(avatar_button)
		var corner_texture_button := Button.new()
		corner_texture_button.text = "Botón"
		corner_texture_button.tooltip_text = "Textura del botón de esquina"
		corner_texture_button.custom_minimum_size = Vector2(48.0, 28.0)
		corner_texture_button.pressed.connect(_choose_player_corner_texture.bind(index))
		row.add_child(corner_texture_button)
		_corner_texture_buttons.append(corner_texture_button)
		var corner_icon_button := Button.new()
		corner_icon_button.custom_minimum_size = Vector2(30.0, 28.0)
		corner_icon_button.expand_icon = true
		corner_icon_button.icon = _corner_icon_texture(_corner_icon_indices[index])
		corner_icon_button.tooltip_text = _corner_icon_tooltip(_corner_icon_indices[index])
		corner_icon_button.pressed.connect(_cycle_corner_icon.bind(index))
		row.add_child(corner_icon_button)
		_corner_icon_buttons.append(corner_icon_button)
		names_grid.add_child(row)

	_individual_section = _make_section(body, "NIVEL INDIVIDUAL")
	var individual_row := HBoxContainer.new()
	individual_row.add_theme_constant_override("separation", 5)
	individual_row.add_child(_make_small_label("Nivel temporal · ajustes iniciales"))
	individual_row.add_spacer(false)
	_individual_avatar_button = Button.new()
	_individual_avatar_button.text = "Personaje"
	_individual_avatar_button.tooltip_text = "Textura del personaje individual"
	_individual_avatar_button.custom_minimum_size = Vector2(92.0, 30.0)
	_individual_avatar_button.pressed.connect(_choose_player_avatar.bind(0))
	individual_row.add_child(_individual_avatar_button)
	_individual_section.add_child(individual_row)
	body.add_child(_build_shared_tab())
	return page

func _build_shared_tab() -> VBoxContainer:
	var body := VBoxContainer.new()
	body.name = "Configuración compartida"
	body.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	body.add_theme_constant_override("separation", 4)
	var shared_title := _make_small_label("COMPONENTES COMPARTIDOS")
	shared_title.add_theme_color_override("font_color", Color("#c9a6ff"))
	shared_title.add_theme_font_size_override("font_size", 10)
	body.add_child(shared_title)
	var columns := HBoxContainer.new()
	columns.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	columns.add_theme_constant_override("separation", 10)
	body.add_child(columns)
	var left_column := VBoxContainer.new()
	left_column.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	left_column.add_theme_constant_override("separation", 4)
	columns.add_child(left_column)
	var right_column := VBoxContainer.new()
	right_column.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	right_column.add_theme_constant_override("separation", 4)
	columns.add_child(right_column)

	var placement := _make_section(left_column, "POSICIÓN INICIAL")
	var placement_row := HBoxContainer.new()
	placement_row.add_theme_constant_override("separation", 4)
	placement.add_child(placement_row)
	placement_row.add_child(_make_small_label("Casa"))
	_home_edge_buttons.clear()
	var home_group := ButtonGroup.new()
	var home_edges: Array[int] = [MinigameDefinitionType.HomeEdge.TOP, MinigameDefinitionType.HomeEdge.RIGHT, MinigameDefinitionType.HomeEdge.BOTTOM, MinigameDefinitionType.HomeEdge.LEFT]
	var home_labels: Array[String] = ["↑", "→", "↓", "←"]
	var home_names: Array[String] = ["Arriba", "Derecha", "Abajo", "Izquierda"]
	for index in home_edges.size():
		var edge_button := _make_segment_button(placement_row, home_labels[index], "Casa · " + home_names[index], home_edges[index], home_group, _on_initial_home_edge_selected, _initial_home_edge)
		edge_button.custom_minimum_size.x = 38.0
		_home_edge_buttons.append(edge_button)
	placement_row.add_spacer(false)
	placement_row.add_child(_make_small_label("HUD"))
	_hud_edge_buttons.clear()
	var hud_group := ButtonGroup.new()
	var hud_edges: Array[int] = [MinigameDefinitionType.StatusHudEdge.TOP, MinigameDefinitionType.StatusHudEdge.BOTTOM]
	var hud_labels: Array[String] = ["↑", "↓"]
	var hud_names: Array[String] = ["Arriba", "Abajo"]
	for index in hud_edges.size():
		var edge_button := _make_segment_button(placement_row, hud_labels[index], "Vidas y tiempo · " + hud_names[index], hud_edges[index], hud_group, _on_initial_hud_edge_selected, _initial_hud_edge)
		edge_button.custom_minimum_size.x = 38.0
		_hud_edge_buttons.append(edge_button)

	var components := _make_section(left_column, "COMPONENTES")
	var component_grid := GridContainer.new()
	component_grid.columns = 3
	component_grid.add_theme_constant_override("h_separation", 3)
	component_grid.add_theme_constant_override("v_separation", 1)
	components.add_child(component_grid)
	for heading in ["", "Usar", "Oculto"]:
		var heading_label := _make_small_label(heading)
		heading_label.add_theme_font_size_override("font_size", 10)
		component_grid.add_child(heading_label)
	for option in SHARED_COMPONENT_OPTIONS:
		var component: int = option[0]
		var name_label := _make_small_label(str(option[1]).replace("Tarjetas de jugador", "Tarjetas").replace("Botones de esquina", "Esquinas").replace("Festejo de puntos", "Festejo").replace("HUD de vidas y tiempo", "Vidas / tiempo"))
		name_label.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
		component_grid.add_child(name_label)
		var enabled_toggle := CheckButton.new()
		enabled_toggle.button_pressed = true
		enabled_toggle.tooltip_text = "Usar en esta ronda"
		_component_selected_options[component] = enabled_toggle
		component_grid.add_child(enabled_toggle)
		var hidden_toggle := CheckButton.new()
		hidden_toggle.tooltip_text = "Iniciar oculto"
		_component_hidden_options[component] = hidden_toggle
		component_grid.add_child(hidden_toggle)
	var textures := _make_section(right_column, "TEXTURAS")
	var texture_row := HBoxContainer.new()
	texture_row.add_theme_constant_override("separation", 5)
	textures.add_child(texture_row)
	_shared_avatar_button = _make_button("Festejo")
	_shared_avatar_button.tooltip_text = "Textura compartida de festejo"
	_shared_avatar_button.pressed.connect(_choose_shared_avatar)
	texture_row.add_child(_shared_avatar_button)
	_shared_corner_texture_button = _make_button("Esquina")
	_shared_corner_texture_button.tooltip_text = "Textura compartida de los botones de esquina"
	_shared_corner_texture_button.pressed.connect(_choose_shared_corner_texture)
	texture_row.add_child(_shared_corner_texture_button)

	var resources := _make_section(right_column, "RECURSOS")
	var resources_row := HBoxContainer.new()
	resources_row.add_theme_constant_override("separation", 4)
	resources.add_child(resources_row)
	_lives_toggle = CheckButton.new()
	_lives_toggle.text = "Vidas"
	_lives_toggle.button_pressed = true
	resources_row.add_child(_lives_toggle)
	_lives_count = _make_spinbox(1, 99, 3, 1)
	_lives_count.custom_minimum_size.x = 62.0
	resources_row.add_child(_labeled_control("×", _lives_count))
	_timer_toggle = CheckButton.new()
	_timer_toggle.text = "Tiempo"
	_timer_toggle.button_pressed = true
	resources_row.add_child(_timer_toggle)
	_timer_seconds = _make_spinbox(1, 3600, 120, 1)
	_timer_seconds.custom_minimum_size.x = 68.0
	resources_row.add_child(_labeled_control("s", _timer_seconds))

	var principle := _make_section(right_column, "PRINCIPIO")
	_principle = TextEdit.new()
	_principle.text = DEFAULT_PRINCIPLE
	_principle.custom_minimum_size.y = 42.0
	_principle.wrap_mode = TextEdit.LINE_WRAPPING_BOUNDARY
	principle.add_child(_principle)
	var principle_flags := HBoxContainer.new()
	principle_flags.add_theme_constant_override("separation", 4)
	principle.add_child(principle_flags)
	_development_notifications_toggle = CheckButton.new()
	_development_notifications_toggle.text = "Aviso"
	_development_notifications_toggle.button_pressed = true
	principle_flags.add_child(_development_notifications_toggle)
	_auto_principle_toggle = CheckButton.new()
	_auto_principle_toggle.text = "Auto"
	_auto_principle_toggle.button_pressed = true
	principle_flags.add_child(_auto_principle_toggle)
	principle_flags.add_child(_make_small_label("Pos."))
	_development_notification_edge_buttons.clear()
	var notification_edge_group := ButtonGroup.new()
	var notification_edges: Array[int] = [
		MinigameDefinitionType.DevelopmentNotificationEdge.TOP,
		MinigameDefinitionType.DevelopmentNotificationEdge.BOTTOM,
	]
	var notification_edge_labels: Array[String] = ["↑", "↓"]
	var notification_edge_names: Array[String] = ["Arriba", "Abajo"]
	for index in notification_edges.size():
		var edge_button := _make_segment_button(
			principle_flags,
			notification_edge_labels[index],
			"Principio · " + notification_edge_names[index],
			notification_edges[index],
			notification_edge_group,
			_on_initial_development_notification_edge_selected,
			_initial_development_notification_edge
		)
		edge_button.custom_minimum_size.x = 34.0
		_development_notification_edge_buttons.append(edge_button)
	return body

func _build_game_tab() -> VBoxContainer:
	var body := VBoxContainer.new()
	body.name = "Partida"
	body.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	body.size_flags_vertical = Control.SIZE_EXPAND_FILL
	body.add_theme_constant_override("separation", 4)
	var round_status := HBoxContainer.new()
	round_status.add_theme_constant_override("separation", 4)
	body.add_child(round_status)
	_activity_summary = _make_small_label("—")
	_activity_summary.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_activity_summary.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	round_status.add_child(_activity_summary)
	_active_player_label = _make_small_label("")
	_active_player_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_RIGHT
	_active_player_label.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	round_status.add_child(_active_player_label)
	_score_label = _make_center_label("", 13)
	_score_label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	_score_label.tooltip_text = "Puntuación interna del minijuego durante la ronda; puntos de copa normalizados al cerrarla"
	body.add_child(_score_label)
	var columns := HBoxContainer.new()
	columns.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	columns.size_flags_vertical = Control.SIZE_EXPAND_FILL
	columns.add_theme_constant_override("separation", 10)
	body.add_child(columns)
	var scoring_column := VBoxContainer.new()
	scoring_column.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	scoring_column.add_theme_constant_override("separation", 3)
	columns.add_child(scoring_column)
	var state_column := VBoxContainer.new()
	state_column.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	state_column.add_theme_constant_override("separation", 3)
	columns.add_child(state_column)
	var scoring_section := _make_section(scoring_column, "PUNTAJE DE RONDA")
	var scoring_players := GridContainer.new()
	scoring_players.columns = 4
	scoring_players.add_theme_constant_override("h_separation", 3)
	scoring_players.add_theme_constant_override("v_separation", 3)
	scoring_section.add_child(scoring_players)
	_scoring_player_group = ButtonGroup.new()
	_scoring_player_buttons.clear()
	for index in 4:
		var player_button := _make_segment_button(scoring_players, "J%d" % (index + 1), "", index, _scoring_player_group, _on_scoring_player_selected, -1)
		player_button.set_meta("player_id", "P%d" % (index + 1))
		_scoring_player_buttons.append(player_button)
	var scoring_row := HBoxContainer.new()
	scoring_row.add_theme_constant_override("separation", 4)
	scoring_section.add_child(scoring_row)
	_point_amount = _make_spinbox(1, 99, 1, 1)
	_point_amount.custom_minimum_size.x = 58.0
	scoring_row.add_child(_labeled_control("Pts", _point_amount))
	_award_button = _make_button("+ Puntos")
	_award_button.tooltip_text = "Sumar puntos y festejar"
	_award_button.pressed.connect(_on_award_pressed)
	scoring_row.add_child(_award_button)
	var action_row := HBoxContainer.new()
	action_row.add_theme_constant_override("separation", 4)
	scoring_section.add_child(action_row)
	_turn_button = _make_button("Siguiente turno")
	_turn_button.pressed.connect(_on_next_turn_pressed)
	action_row.add_child(_turn_button)
	_complete_round_button = _make_button("Cerrar ronda")
	_complete_round_button.tooltip_text = "Convierte el marcador del minijuego a puntos de copa por posición"
	_complete_round_button.pressed.connect(_on_complete_round_pressed)
	action_row.add_child(_complete_round_button)
	_approve_button = _make_button("Aprobar")
	_approve_button.pressed.connect(_on_individual_result_pressed.bind(true))
	action_row.add_child(_approve_button)
	_fail_button = _make_button("Reprobar")
	_fail_button.pressed.connect(_on_individual_result_pressed.bind(false))
	action_row.add_child(_fail_button)
	var component_section := _make_section(state_column, "COMPONENTES")
	var component_grid := GridContainer.new()
	component_grid.columns = 2
	component_grid.add_theme_constant_override("h_separation", 3)
	component_grid.add_theme_constant_override("v_separation", 2)
	component_section.add_child(component_grid)
	_component_visibility_buttons.clear()
	for option in SHARED_COMPONENT_OPTIONS:
		var component: int = option[0]
		var button := _make_button(_component_short_name(component))
		button.toggle_mode = true
		button.tooltip_text = "%s · mostrar u ocultar" % str(option[1])
		button.pressed.connect(_on_component_visibility_toggled.bind(component, button))
		_component_visibility_buttons[component] = button
		component_grid.add_child(button)
	var placement_section := _make_section(state_column, "POSICIÓN EN PARTIDA")
	var home_row := HBoxContainer.new()
	home_row.add_theme_constant_override("separation", 3)
	placement_section.add_child(home_row)
	home_row.add_child(_make_small_label("Casa"))
	_home_position_buttons.clear()
	var home_group := ButtonGroup.new()
	var home_edges: Array[int] = [MinigameDefinitionType.HomeEdge.TOP, MinigameDefinitionType.HomeEdge.RIGHT, MinigameDefinitionType.HomeEdge.BOTTOM, MinigameDefinitionType.HomeEdge.LEFT]
	var home_labels: Array[String] = ["↑", "→", "↓", "←"]
	var home_names: Array[String] = ["Arriba", "Derecha", "Abajo", "Izquierda"]
	for index in home_edges.size():
		var edge_button := _make_segment_button(home_row, home_labels[index], "Mover casa · " + home_names[index], home_edges[index], home_group, _on_home_position_selected, _current_home_edge)
		edge_button.custom_minimum_size.x = 38.0
		_home_position_buttons.append(edge_button)
	home_row.add_spacer(false)
	home_row.add_child(_make_small_label("HUD"))
	_status_hud_position_buttons.clear()
	var live_hud_group := ButtonGroup.new()
	var live_hud_edges: Array[int] = [MinigameDefinitionType.StatusHudEdge.TOP, MinigameDefinitionType.StatusHudEdge.BOTTOM]
	var live_hud_labels: Array[String] = ["↑", "↓"]
	var live_hud_names: Array[String] = ["Arriba", "Abajo"]
	for index in live_hud_edges.size():
		var edge_button := _make_segment_button(home_row, live_hud_labels[index], "Mover vidas y tiempo · " + live_hud_names[index], live_hud_edges[index], live_hud_group, _on_status_hud_position_selected, _current_hud_edge)
		edge_button.custom_minimum_size.x = 38.0
		_status_hud_position_buttons.append(edge_button)
	var resource_section := _make_section(state_column, "VIDAS · TIEMPO")
	var resource_status_row := HBoxContainer.new()
	resource_status_row.add_theme_constant_override("separation", 4)
	resource_section.add_child(resource_status_row)
	_life_status_label = _make_small_label("Vidas —")
	_life_status_label.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_life_status_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	resource_status_row.add_child(_life_status_label)
	_timer_status_label = _make_small_label("Tiempo —")
	_timer_status_label.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_timer_status_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	resource_status_row.add_child(_timer_status_label)
	var life_actions := GridContainer.new()
	life_actions.columns = 3
	life_actions.add_theme_constant_override("h_separation", 2)
	life_actions.add_theme_constant_override("v_separation", 2)
	resource_section.add_child(life_actions)
	_lose_life_button = _make_button("− Vida")
	_lose_life_button.pressed.connect(_on_lose_life_pressed)
	life_actions.add_child(_lose_life_button)
	_restore_life_button = _make_button("+ Vida")
	_restore_life_button.pressed.connect(_on_restore_life_pressed)
	life_actions.add_child(_restore_life_button)
	_pause_timer_button = _make_button("Pausa")
	_pause_timer_button.pressed.connect(_on_pause_timer_pressed)
	life_actions.add_child(_pause_timer_button)
	_resume_timer_button = _make_button("Seguir")
	_resume_timer_button.pressed.connect(_on_resume_timer_pressed)
	life_actions.add_child(_resume_timer_button)
	_reset_timer_button = _make_button("Reiniciar")
	_reset_timer_button.pressed.connect(_on_reset_timer_pressed)
	life_actions.add_child(_reset_timer_button)
	_stop_timer_button = _make_button("Detener")
	_stop_timer_button.pressed.connect(_on_stop_timer_pressed)
	life_actions.add_child(_stop_timer_button)
	return body

func _build_notice_tab() -> VBoxContainer:
	var body := VBoxContainer.new()
	body.name = "Avisos"
	body.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	body.size_flags_vertical = Control.SIZE_EXPAND_FILL
	body.add_theme_constant_override("separation", 3)
	var notice_row := HBoxContainer.new()
	notice_row.add_theme_constant_override("separation", 3)
	body.add_child(notice_row)
	_notice_text = TextEdit.new()
	_notice_text.text = DEFAULT_PRINCIPLE
	_notice_text.custom_minimum_size = Vector2(0.0, 46.0)
	_notice_text.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_notice_text.wrap_mode = TextEdit.LINE_WRAPPING_BOUNDARY
	notice_row.add_child(_notice_text)
	_notice_duration = _make_spinbox(1, 15, 3, 1)
	_notice_duration.custom_minimum_size.x = 64.0
	notice_row.add_child(_labeled_control("Segundos", _notice_duration))
	var show_notice := _make_button("Enviar")
	show_notice.custom_minimum_size.x = 72.0
	show_notice.pressed.connect(_on_show_notice_pressed)
	notice_row.add_child(show_notice)
	_event_log = Label.new()
	_event_log.custom_minimum_size.y = 48.0
	_event_log.size_flags_vertical = Control.SIZE_EXPAND_FILL
	_event_log.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	_event_log.vertical_alignment = VERTICAL_ALIGNMENT_TOP
	_event_log.add_theme_color_override("font_color", Color("#c9a6ff"))
	body.add_child(_event_log)
	return body

func _wrap_in_scroll(content: Control) -> Control:
	var page := Control.new()
	page.name = content.name
	var scroll := ScrollContainer.new()
	scroll.set_anchors_preset(Control.PRESET_FULL_RECT)
	scroll.horizontal_scroll_mode = ScrollContainer.SCROLL_MODE_DISABLED
	page.add_child(scroll)
	content.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	content.size_flags_vertical = Control.SIZE_EXPAND_FILL
	scroll.add_child(content)
	return page

func _build_file_dialog() -> void:
	_file_dialog = FileDialog.new()
	_file_dialog.file_mode = FileDialog.FILE_MODE_OPEN_FILE
	_file_dialog.access = FileDialog.ACCESS_FILESYSTEM
	_file_dialog.filters = PackedStringArray(["*.png, *.jpg, *.jpeg, *.webp; Imágenes raster"])
	_file_dialog.file_selected.connect(_on_avatar_file_selected)
	add_child(_file_dialog)

func _build_corner_texture_file_dialog() -> void:
	_corner_texture_file_dialog = FileDialog.new()
	_corner_texture_file_dialog.file_mode = FileDialog.FILE_MODE_OPEN_FILE
	_corner_texture_file_dialog.access = FileDialog.ACCESS_FILESYSTEM
	_corner_texture_file_dialog.filters = PackedStringArray(["*.png, *.jpg, *.jpeg, *.webp; Texturas del juego"])
	_corner_texture_file_dialog.file_selected.connect(_on_corner_texture_file_selected)
	var art_directory := ProjectSettings.globalize_path("res://assets/art")
	if DirAccess.dir_exists_absolute(art_directory):
		_corner_texture_file_dialog.current_dir = art_directory
	add_child(_corner_texture_file_dialog)

func _build_config() -> ActivityConfigType:
	var config := ActivityConfigType.new()
	config.activity_id = "framework-controller"
	config.shared_character_texture = (
		_load_avatar(_shared_avatar_path)
		if not _shared_avatar_path.is_empty()
		else DEFAULT_REWARD_CHARACTER
	)
	config.shared_corner_action_texture = _load_avatar(_shared_corner_texture_path)
	var is_individual := _selected_mode == ActivityConfigType.Mode.INDIVIDUAL
	var selected_games: Array[Dictionary] = []
	if is_individual:
		selected_games.append(MINIGAME_CATALOG.get_individual_level())
	else:
		for game_id in _selected_game_ids:
			var game := MINIGAME_CATALOG.get_cup_game(game_id)
			if not game.is_empty():
				selected_games.append(game)
	for index in selected_games.size():
		var game: Dictionary = selected_games[index]
		var definition := MinigameDefinitionType.new()
		definition.game_id = str(game.id)
		definition.display_name = str(game.title)
		definition.scene = game.scene as PackedScene
		definition.uses_turns = not is_individual and bool(game.uses_turns)
		definition.home_edge = _initial_home_edge
		definition.status_hud_edge = _initial_hud_edge
		var selected_components := 0
		var initially_hidden_components := 0
		for option in SHARED_COMPONENT_OPTIONS:
			var component: int = option[0]
			if bool(_component_selected_options[component].button_pressed):
				selected_components = selected_components | component
				if bool(_component_hidden_options[component].button_pressed):
					initially_hidden_components = initially_hidden_components | component
		definition.selected_shared_components = selected_components
		definition.initially_hidden_shared_components = initially_hidden_components
		definition.uses_development_notifications = _development_notifications_toggle.button_pressed
		definition.development_notification_edge = _initial_development_notification_edge
		definition.uses_lives = _lives_toggle.button_pressed
		definition.starting_lives = int(_lives_count.value)
		definition.uses_timer = _timer_toggle.button_pressed
		definition.timer_duration_seconds = _timer_seconds.value
		definition.development_principle = _principle.text.strip_edges() if _auto_principle_toggle.button_pressed else ""
		config.rounds.append(definition)
	config.definition = config.rounds[0]
	config.total_rounds = config.rounds.size()
	if is_individual:
		var player := PlayerInputType.new()
		player.player_id = "P1"
		player.player_name = ""
		player.character_texture = _load_avatar(_avatar_paths[0])
		config.set_individual_roster([player])
	else:
		config.team_mode = _team_toggle.button_pressed
		var count := _selected_player_count
		var players: Array[PlayerInputType] = []
		for index in count:
			var player := PlayerInputType.new()
			player.player_id = "P%d" % (index + 1)
			player.player_name = _name_inputs[index].text.strip_edges()
			player.seat = ActivityConfigType.PLAYER_SEAT_ORDER[index]
			player.character_texture = _load_avatar(_avatar_paths[index])
			player.corner_action_texture = _load_avatar(_corner_texture_paths[index])
			player.corner_action_icon_texture = _corner_icon_texture(_corner_icon_indices[index])
			players.append(player)
		config.set_player_roster(players)
	return config

func _bind_connector(connector) -> void:
	_connector = connector
	_round_context = null
	_round_scores.clear()
	if _connector == null:
		_refresh_runtime()
		return
	_connector.round_context_received.connect(_on_round_context_received)
	_connector.active_player_changed.connect(_on_active_player_changed)
	_connector.lives_changed.connect(_on_lives_changed)
	_connector.lives_depleted.connect(_on_lives_depleted)
	_connector.timer_changed.connect(_on_timer_changed)
	_connector.timer_expired.connect(_on_timer_expired)
	_connector.home_edge_changed.connect(_on_home_edge_changed)
	_connector.status_hud_edge_changed.connect(_on_status_hud_edge_changed)
	var context = _connector.get_round_context()
	if context != null:
		_on_round_context_received(context)

func _layout_panel(viewport_size: Vector2 = Vector2.ZERO) -> void:
	if not is_inside_tree() or _panel == null:
		return
	var viewport := viewport_size if viewport_size.x > 0.0 and viewport_size.y > 0.0 else get_viewport_rect().size
	var panel_size: Vector2
	if viewport.x < 900.0 or viewport.y < 500.0:
		var safe_horizontal_inset := minf(140.0, viewport.x * 0.18)
		var safe_vertical_inset := minf(84.0, viewport.y * 0.22)
		panel_size = Vector2(
			maxf(1.0, viewport.x - safe_horizontal_inset * 2.0),
			maxf(1.0, viewport.y - safe_vertical_inset * 2.0)
		)
	else:
		panel_size = Vector2(minf(720.0, viewport.x - 32.0), minf(408.0, viewport.y - 32.0))
	_panel.position = (viewport - panel_size) * 0.5
	_panel.size = panel_size

func _make_section(parent: Control, title_text: String) -> VBoxContainer:
	var box := VBoxContainer.new()
	box.add_theme_constant_override("separation", 1)
	parent.add_child(box)
	var title := _make_small_label(title_text)
	title.add_theme_color_override("font_color", Color("#c9a6ff"))
	title.add_theme_font_size_override("font_size", 10)
	box.add_child(title)
	return box

func _make_spinbox(minimum: float, maximum: float, initial: float, step: float) -> SpinBox:
	var spin := SpinBox.new()
	spin.min_value = minimum
	spin.max_value = maximum
	spin.step = step
	spin.value = initial
	spin.custom_minimum_size.x = 82.0
	return spin

func _labeled_control(caption: String, control: Control) -> HBoxContainer:
	var row := HBoxContainer.new()
	row.add_theme_constant_override("separation", 4)
	var label := _make_small_label(caption)
	label.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	row.add_child(label)
	row.add_child(control)
	return row

func _make_button(caption: String) -> Button:
	var button := Button.new()
	button.text = caption
	button.custom_minimum_size = Vector2(0.0, 28.0)
	button.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	return button

func _button_style(color: Color) -> StyleBoxFlat:
	var style := StyleBoxFlat.new()
	style.bg_color = color
	style.set_corner_radius_all(8)
	style.content_margin_left = 12.0
	style.content_margin_right = 12.0
	return style

func _make_segment_button(parent: Control, caption: String, hint: String, value: int, group: ButtonGroup, callback: Callable, selected_value: int) -> Button:
	var button := _make_button(caption)
	button.toggle_mode = true
	button.button_group = group
	button.button_pressed = value == selected_value
	button.tooltip_text = hint
	button.set_meta("selection_value", value)
	button.pressed.connect(callback.bind(value))
	parent.add_child(button)
	return button

func _make_center_label(caption: String, font_size: int) -> Label:
	var label := Label.new()
	label.text = caption
	label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	label.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	label.add_theme_font_size_override("font_size", font_size)
	return label

func _make_small_label(caption: String) -> Label:
	var label := Label.new()
	label.text = caption
	label.add_theme_font_size_override("font_size", 12)
	return label

func _on_mode_changed(mode: int) -> void:
	_selected_mode = mode
	for index in _mode_buttons.size():
		_mode_buttons[index].button_pressed = index == mode
	var is_individual := mode == ActivityConfigType.Mode.INDIVIDUAL
	_multiplayer_section.visible = not is_individual
	_individual_section.visible = is_individual
	_on_player_count_changed(_selected_player_count)

func _on_player_count_selected(count: int) -> void:
	_on_player_count_changed(count)

func _on_player_count_changed(count: int) -> void:
	_selected_player_count = count
	for button in _player_count_buttons:
		button.button_pressed = int(button.get_meta("selection_value")) == count
	var mode_is_individual := _selected_mode == ActivityConfigType.Mode.INDIVIDUAL
	for index in 4:
		var row := _name_inputs[index].get_parent() as Control
		row.visible = not mode_is_individual and index < count

func _on_catalog_game_toggled(selected: bool, game_id: String) -> void:
	if selected:
		if not _selected_game_ids.has(game_id):
			_selected_game_ids.append(game_id)
	else:
		if _selected_game_ids.size() <= 1:
			var row_data: Dictionary = _minigame_rows.get(game_id, {})
			var toggle := row_data.get("toggle") as CheckButton
			if toggle != null:
				toggle.set_pressed_no_signal(true)
			return
		_selected_game_ids.erase(game_id)
	_update_minigame_rows()

func _move_catalog_game(game_id: String, direction: int) -> void:
	var index := _selected_game_ids.find(game_id)
	var target_index := index + direction
	if index < 0 or target_index < 0 or target_index >= _selected_game_ids.size():
		return
	var moved_id := _selected_game_ids[index]
	_selected_game_ids[index] = _selected_game_ids[target_index]
	_selected_game_ids[target_index] = moved_id
	_update_minigame_rows()

func _update_minigame_rows() -> void:
	if _game_list_container == null:
		return
	var display_order := _selected_game_ids.duplicate()
	for game in MINIGAME_CATALOG.get_cup_games():
		var game_id := str(game.id)
		if not display_order.has(game_id):
			display_order.append(game_id)
	for index in display_order.size():
		var game_id: String = display_order[index]
		var row_data: Dictionary = _minigame_rows.get(game_id, {})
		var row := row_data.get("row") as Control
		var selected_toggle := row_data.get("toggle") as CheckButton
		var move_up := row_data.get("up") as Button
		var move_down := row_data.get("down") as Button
		if row == null:
			continue
		_game_list_container.move_child(row, index)
		var selected_index := _selected_game_ids.find(game_id)
		if selected_toggle != null:
			selected_toggle.set_pressed_no_signal(selected_index >= 0)
			var game_info := MINIGAME_CATALOG.get_cup_game(game_id)
			var game_title := str(game_info.get("title", game_id))
			selected_toggle.text = "%d · %s" % [selected_index + 1, game_title] if selected_index >= 0 else "+  %s" % game_title
		if move_up != null:
			move_up.disabled = selected_index <= 0
		if move_down != null:
			move_down.disabled = selected_index < 0 or selected_index >= _selected_game_ids.size() - 1
	if _minigame_count_label != null:
		_minigame_count_label.text = "%d ronda%s" % [
			_selected_game_ids.size(),
			"" if _selected_game_ids.size() == 1 else "s"
		]

func _cycle_corner_icon(player_index: int) -> void:
	if player_index < 0 or player_index >= _corner_icon_indices.size():
		return
	_corner_icon_indices[player_index] = (_corner_icon_indices[player_index] + 1) % (CORNER_ACTION_ICON_TEXTURES.size() + 1)
	var icon_index: int = _corner_icon_indices[player_index]
	var icon_button := _corner_icon_buttons[player_index]
	icon_button.icon = _corner_icon_texture(icon_index)
	icon_button.tooltip_text = _corner_icon_tooltip(icon_index)

func _corner_icon_texture(icon_index: int) -> Texture2D:
	if icon_index < 0 or icon_index >= CORNER_ACTION_ICON_TEXTURES.size():
		return null
	return CORNER_ACTION_ICON_TEXTURES[icon_index]

func _corner_icon_tooltip(icon_index: int) -> String:
	if icon_index < 0 or icon_index >= CORNER_ACTION_ICON_NAMES.size():
		return "Sin ícono · clic para cambiar"
	return "Ícono de esquina: %s · clic para cambiar" % CORNER_ACTION_ICON_NAMES[icon_index]

func _on_apply_activity_pressed() -> void:
	activity_start_requested.emit(_build_config())

func _on_round_context_received(context) -> void:
	_round_context = context
	_round_scores.clear()
	for recipient_id in context.score_recipient_ids:
		_round_scores[recipient_id] = 0
	if _notice_text != null and _notice_text.text.strip_edges().is_empty():
		_notice_text.text = context.development_principle
	_update_player_options()
	_update_component_visibility_options()
	_current_home_edge = context.home_edge
	_current_hud_edge = context.status_hud_edge
	_select_edge_button(_home_position_buttons, _current_home_edge)
	_select_edge_button(_status_hud_position_buttons, _current_hud_edge)
	_update_mode_controls()
	_refresh_runtime()

func _update_component_visibility_options() -> void:
	if _round_context == null:
		return
	_component_visibility_state.clear()
	for option in SHARED_COMPONENT_OPTIONS:
		var component: int = option[0]
		var available: bool = (_round_context.available_shared_components & component) != 0
		var selected: bool = (_round_context.selected_shared_components & component) != 0
		var initially_hidden: bool = (_round_context.initially_hidden_shared_components & component) != 0
		var visible := selected and not initially_hidden
		_component_visibility_state[component] = visible
		var button: Button = _component_visibility_buttons.get(component)
		if button != null:
			button.button_pressed = visible
			button.disabled = not available or not selected
			button.tooltip_text = "%s · %s" % [str(option[1]), "visible" if visible else "oculto"]

func _on_component_visibility_toggled(component: int, button: Button) -> void:
	var show_component := button.button_pressed
	if _connector == null or not _connector.set_shared_component_visible(component, show_component):
		button.button_pressed = bool(_component_visibility_state.get(component, false))
		log_event("Componente no disponible en esta ronda.")
		return
	_component_visibility_state[component] = show_component
	var name := _component_short_name(component).to_lower()
	button.tooltip_text = "%s · %s" % [name, "visible" if show_component else "oculto"]
	log_event("%s · %s" % [name, "visible" if show_component else "oculto"])

func _on_initial_home_edge_selected(edge: int) -> void:
	_initial_home_edge = edge

func _on_initial_hud_edge_selected(edge: int) -> void:
	_initial_hud_edge = edge

func _on_initial_development_notification_edge_selected(edge: int) -> void:
	_initial_development_notification_edge = edge

func _on_home_position_selected(edge: int) -> void:
	if _connector == null or not _connector.request_home_edge(edge):
		_select_edge_button(_home_position_buttons, _current_home_edge)
		log_event("Casa no disponible.")
		return
	_current_home_edge = edge
	_select_edge_button(_home_position_buttons, edge)
	log_event("Casa movida a %s." % _home_edge_label(edge))

func _on_status_hud_position_selected(edge: int) -> void:
	if _connector == null or not _connector.request_status_hud_edge(edge):
		_select_edge_button(_status_hud_position_buttons, _current_hud_edge)
		log_event("HUD no disponible.")
		return
	_current_hud_edge = edge
	_select_edge_button(_status_hud_position_buttons, edge)
	log_event("Vidas y tiempo movidos a %s." % ("arriba" if edge == MinigameDefinitionType.StatusHudEdge.TOP else "abajo"))

func _on_home_edge_changed(edge: int) -> void:
	_current_home_edge = edge
	_select_edge_button(_home_position_buttons, edge)

func _on_status_hud_edge_changed(edge: int) -> void:
	_current_hud_edge = edge
	_select_edge_button(_status_hud_position_buttons, edge)

func _select_edge_button(buttons: Array[Button], edge: int) -> void:
	for button in buttons:
		button.set_pressed_no_signal(int(button.get_meta("selection_value")) == edge)

func _component_short_name(component: int) -> String:
	match component:
		MinigameDefinitionType.SharedComponent.PLAYER_CARDS:
			return "Jugadores"
		MinigameDefinitionType.SharedComponent.CORNER_ACTIONS:
			return "Esquinas"
		MinigameDefinitionType.SharedComponent.REWARD_CHARACTERS:
			return "Festejo"
		MinigameDefinitionType.SharedComponent.STATUS_HUD:
			return "HUD"
		_:
			return "Componente"

func _home_edge_label(edge: int) -> String:
	match edge:
		MinigameDefinitionType.HomeEdge.RIGHT:
			return "la derecha"
		MinigameDefinitionType.HomeEdge.BOTTOM:
			return "abajo"
		MinigameDefinitionType.HomeEdge.LEFT:
			return "la izquierda"
		_:
			return "arriba"

func _update_player_options() -> void:
	if _connector == null:
		return
	var player_ids: Array = _connector.get_active_player_ids()
	_selected_player_id = ""
	for index in _scoring_player_buttons.size():
		var button := _scoring_player_buttons[index]
		button.visible = index < player_ids.size() and _round_context != null and not _round_context.individual_mode and not _round_context.uses_turns
		button.disabled = _round_context != null and _round_context.uses_turns
		if index < player_ids.size():
			var player_id := str(player_ids[index])
			button.set_meta("player_id", player_id)
			button.text = _host.get_player_display_name(player_id)
			if _selected_player_id.is_empty():
				_selected_player_id = player_id
				button.set_pressed_no_signal(true)
		else:
			button.set_pressed_no_signal(false)
	if _round_context != null and _round_context.uses_turns:
		_select_active_player(_connector.get_active_player_id())

func _on_scoring_player_selected(index: int) -> void:
	if index < 0 or index >= _scoring_player_buttons.size():
		return
	_selected_player_id = str(_scoring_player_buttons[index].get_meta("player_id", ""))

func _update_mode_controls() -> void:
	if _round_context == null:
		return
	var individual: bool = _round_context.individual_mode
	var multiplayer := not individual
	var active_player_count: int = _connector.get_active_player_ids().size() if _connector != null else 0
	for index in _scoring_player_buttons.size():
		var player_button := _scoring_player_buttons[index]
		player_button.visible = multiplayer and not _round_context.uses_turns and index < active_player_count
		player_button.disabled = _round_context.uses_turns
	_point_amount.visible = multiplayer
	_award_button.visible = multiplayer
	_turn_button.visible = multiplayer
	_complete_round_button.visible = multiplayer
	_approve_button.visible = individual
	_fail_button.visible = individual
	_turn_button.disabled = not _round_context.uses_turns
	_lose_life_button.disabled = not _round_context.uses_lives
	_restore_life_button.disabled = not _round_context.uses_lives
	var has_timer: bool = _round_context.uses_timer
	_pause_timer_button.disabled = not has_timer
	_resume_timer_button.disabled = not has_timer
	_reset_timer_button.disabled = not has_timer
	_stop_timer_button.disabled = not has_timer
	if _game_tab != null:
		var is_completed := _host != null and (_host.is_round_complete() or _host.is_activity_cancelled())
		_award_button.disabled = is_completed
		_turn_button.disabled = not _round_context.uses_turns or is_completed
		_complete_round_button.disabled = is_completed
		_approve_button.disabled = _host != null and (_host.is_activity_complete() or _host.is_activity_cancelled())
		_fail_button.disabled = _approve_button.disabled
		var can_move_hud: bool = (_round_context.selected_shared_components & MinigameDefinitionType.SharedComponent.STATUS_HUD) != 0 and (_round_context.uses_lives or _round_context.uses_timer)
		for button in _home_position_buttons:
			button.disabled = is_completed
		for button in _status_hud_position_buttons:
			button.disabled = is_completed or not can_move_hud
		for option in SHARED_COMPONENT_OPTIONS:
			var component: int = option[0]
			var button: Button = _component_visibility_buttons.get(component)
			if button != null:
				var available: bool = (_round_context.available_shared_components & component) != 0
				var selected: bool = (_round_context.selected_shared_components & component) != 0
				button.disabled = is_completed or not available or not selected

func _refresh_runtime() -> void:
	if _host == null or _activity_summary == null:
		return
	if _round_context == null:
		_activity_summary.text = "Sin actividad"
		_score_label.text = ""
		return
	var round_title: String = _round_context.game_display_name if not _round_context.game_display_name.is_empty() else ("Nivel individual" if _round_context.individual_mode else "Minijuego")
	_activity_summary.text = "%s · %d/%d" % [round_title, _round_context.round_index + 1, _round_context.total_rounds]
	var score_lines: Array[String] = []
	var round_is_complete := _host.is_round_complete()
	for recipient_id in _round_context.score_recipient_ids:
		var round_points := int(_round_scores.get(recipient_id, 0))
		var total_points := 0
		var scoreboard = _host.get_accumulated_scores()
		if scoreboard != null:
			var total = scoreboard.get_total(recipient_id)
			if total != null:
				total_points = total.points
		var points_text := "%s +%d · copa %d" % [_recipient_name(recipient_id), round_points, total_points] if round_is_complete else "%s juego %d · copa %d" % [_recipient_name(recipient_id), round_points, total_points]
		score_lines.append(points_text)
	_score_label.text = "  ·  ".join(score_lines)
	_update_active_player_label(_connector.get_active_player_id() if _connector != null else "")
	_update_resource_status()
	_update_mode_controls()

func _recipient_name(recipient_id: String) -> String:
	if _round_context.team_mode:
		if recipient_id == ActivityConfigType.TEAM_RECIPIENT_LEFT_ID:
			return "Equipo izquierdo"
		if recipient_id == ActivityConfigType.TEAM_RECIPIENT_RIGHT_ID:
			return "Equipo derecho"
		return recipient_id
	return _host.get_player_display_name(recipient_id)

func _update_active_player_label(player_id: String) -> void:
	if _active_player_label == null:
		return
	if _round_context == null or not _round_context.uses_turns:
		_active_player_label.text = ""
		_active_player_label.visible = false
	elif player_id.is_empty():
		_active_player_label.text = "Turno: —"
		_active_player_label.visible = true
	else:
		_active_player_label.text = "Turno: %s" % _host.get_player_display_name(player_id)
		_active_player_label.visible = true

func _update_resource_status() -> void:
	if _connector == null or _round_context == null:
		return
	if _round_context.uses_lives:
		_life_status_label.text = "Vidas %d / %d" % [_connector.get_lives_remaining(), _connector.get_lives_maximum()]
	else:
		_life_status_label.text = "Vidas —"
	if _round_context.uses_timer:
		_timer_status_label.text = "Tiempo %s" % _format_time(_connector.get_timer_remaining_seconds())
	else:
		_timer_status_label.text = "Tiempo —"

func _format_time(seconds: float) -> String:
	var total_seconds := maxi(0, int(ceil(seconds)))
	return "%02d:%02d" % [int(total_seconds / 60), total_seconds % 60]

func _on_award_pressed() -> void:
	if _connector == null or _selected_player_id.is_empty():
		return
	var player_id: String = _connector.get_active_player_id() if _round_context != null and _round_context.uses_turns else _selected_player_id
	var recipient_id: String = _connector.get_score_recipient_id(player_id)
	var amount := int(_point_amount.value)
	if recipient_id.is_empty() or not _connector.notify_points_awarded(player_id, amount):
		log_event("No se aceptó la notificación de puntos.")
		return
	_round_scores[recipient_id] = int(_round_scores.get(recipient_id, 0)) + amount
	log_event("+%d punto(s): %s" % [amount, _host.get_player_display_name(player_id)])
	_refresh_runtime()

func _on_next_turn_pressed() -> void:
	if _connector != null and _connector.request_next_turn():
		log_event("Turno solicitado al marco.")

func _on_complete_round_pressed() -> void:
	if _connector == null or _round_context == null:
		return
	var result = DemoRoundEvaluatorType.result_from_internal_scores(_round_context.score_recipient_ids, _round_scores)
	if result == null:
		log_event("No se pudo calcular el resultado del controlador.")
		return
	var receipt = _connector.submit_multiplayer_result(result)
	if receipt == null or not receipt.accepted:
		log_event("El marco rechazó el resultado del controlador.")
		return
	_round_scores.clear()
	var place_awards: Array[String] = []
	for entry in result.entries:
		_round_scores[entry.recipient_id] = entry.points
		place_awards.append("%s +%d" % [_recipient_name(entry.recipient_id), entry.points])
	log_event("Puntos enviados · %s" % " · ".join(place_awards))
	_refresh_runtime()

func _on_individual_result_pressed(passed: bool) -> void:
	if _connector == null:
		return
	var result := IndividualLevelResultType.new()
	result.passed = passed
	_connector.submit_individual_result(result)
	log_event("Resultado individual enviado: %s." % ("aprobado" if passed else "no aprobado"))
	_refresh_runtime()

func _on_lose_life_pressed() -> void:
	if _connector != null and _connector.lose_life():
		log_event("Vida descontada.")
	_update_resource_status()

func _on_restore_life_pressed() -> void:
	if _connector != null and _connector.restore_life():
		log_event("Vida restaurada.")
	_update_resource_status()

func _on_pause_timer_pressed() -> void:
	if _connector != null and _connector.pause_timer():
		log_event("Temporizador pausado.")
	_update_resource_status()

func _on_resume_timer_pressed() -> void:
	if _connector != null and _connector.resume_timer():
		log_event("Temporizador reanudado.")
	_update_resource_status()

func _on_reset_timer_pressed() -> void:
	if _connector != null and _connector.reset_timer():
		log_event("Temporizador reiniciado.")
	_update_resource_status()

func _on_stop_timer_pressed() -> void:
	if _connector != null:
		_connector.stop_timer()
		log_event("Temporizador detenido.")
	_update_resource_status()

func _on_show_notice_pressed() -> void:
	var message := _notice_text.text.strip_edges() if _notice_text != null else ""
	if message.is_empty():
		log_event("Escribe el mensaje que quieres mostrar.")
		return
	if _host == null or _round_context == null:
		log_event("Todavía no hay una ronda activa.")
		return
	if _host.is_round_complete() or _host.is_activity_complete() or _host.is_activity_cancelled():
		log_event("La ronda ya terminó; el aviso no se envió.")
		return
	if not _round_context.uses_development_notifications:
		log_event("Los avisos están desactivados en esta ronda.")
		return
	if _host.show_development_notification(message, _notice_duration.value):
		log_event("Notificación enviada al marco.")
	else:
		log_event("El marco rechazó el aviso; revisa la configuración de esta ronda.")

func _on_active_player_changed(player_id: String) -> void:
	_update_active_player_label(player_id)
	if _round_context != null and _round_context.uses_turns:
		_select_active_player(player_id)
	if not player_id.is_empty() and _host != null:
		log_event("Turno de %s." % _host.get_player_display_name(player_id))

func _select_active_player(player_id: String) -> void:
	if player_id.is_empty():
		return
	_selected_player_id = player_id
	for button in _scoring_player_buttons:
		button.set_pressed_no_signal(str(button.get_meta("player_id", "")) == player_id)

func _on_lives_changed(_remaining: int, _maximum: int) -> void:
	_update_resource_status()

func _on_lives_depleted() -> void:
	log_event("Ronda terminada · vidas 0")
	_update_resource_status()

func _on_timer_changed(_remaining: float, _duration: float) -> void:
	_update_resource_status()

func _on_timer_expired() -> void:
	log_event("Ronda terminada · tiempo 0")
	_update_resource_status()

func _on_active_connector_changed(connector) -> void:
	if connector == null or connector == _connector:
		return
	_bind_connector(connector)
	log_event("Se abrió la siguiente ronda.")

func _choose_player_avatar(index: int) -> void:
	_file_dialog_player = index
	_file_dialog.popup_centered_ratio(0.72)

func _choose_shared_avatar() -> void:
	_file_dialog_player = -1
	_file_dialog.popup_centered_ratio(0.72)

func _choose_player_corner_texture(index: int) -> void:
	_corner_file_dialog_player = index
	_corner_texture_file_dialog.popup_centered_ratio(0.72)

func _choose_shared_corner_texture() -> void:
	_corner_file_dialog_player = -1
	_corner_texture_file_dialog.popup_centered_ratio(0.72)

func _on_avatar_file_selected(path: String) -> void:
	if _file_dialog_player == -1:
		_shared_avatar_path = path
		_shared_avatar_button.text = "Festejo: %s" % path.get_file().get_basename().left(12)
		_shared_avatar_button.tooltip_text = path
	elif _file_dialog_player >= 0 and _file_dialog_player < _avatar_paths.size():
		_avatar_paths[_file_dialog_player] = path
		_avatar_buttons[_file_dialog_player].text = path.get_file().get_basename().left(12)
		_avatar_buttons[_file_dialog_player].tooltip_text = path
		if _file_dialog_player == 0 and _individual_avatar_button != null:
			_individual_avatar_button.text = path.get_file().get_basename().left(24)
	_file_dialog_player = -2

func _on_corner_texture_file_selected(path: String) -> void:
	if _corner_file_dialog_player == -1:
		_shared_corner_texture_path = path
		_shared_corner_texture_button.text = "Esq: %s" % path.get_file().get_basename().left(12)
		_shared_corner_texture_button.tooltip_text = path
	elif _corner_file_dialog_player >= 0 and _corner_file_dialog_player < _corner_texture_paths.size():
		_corner_texture_paths[_corner_file_dialog_player] = path
		_corner_texture_buttons[_corner_file_dialog_player].text = path.get_file().get_basename().left(12)
		_corner_texture_buttons[_corner_file_dialog_player].tooltip_text = path
	_corner_file_dialog_player = -2

func _load_avatar(path: String) -> Texture2D:
	if path.is_empty():
		return null
	var image := Image.new()
	if image.load(path) != OK:
		return null
	return ImageTexture.create_from_image(image)
