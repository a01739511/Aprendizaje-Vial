extends Control
class_name ConsumerExampleMultiplayerRound

const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")

var _connector
var _points := {"P1": 0, "P2": 0}
var _round_number := 1
var _total_rounds := 1
var _submit_button: Button
var _points_label: Label

func _ready() -> void:
	_connector = get_node("Connector")
	_connector.round_context_received.connect(_on_round_context_received)
	_build_panel()
	var viewport := get_viewport()
	if viewport != null and not viewport.size_changed.is_connected(_layout_panel):
		viewport.size_changed.connect(_layout_panel)
	_layout_panel()

func submit_points(player_one_points: int, player_two_points: int) -> void:
	_points["P1"] = maxi(player_one_points, 0)
	_points["P2"] = maxi(player_two_points, 0)
	_update_points_label()
	if _submit_button != null:
		_submit_button.disabled = true
	var result := MultiplayerRoundResultType.new()
	for player_id in ["P1", "P2"]:
		var entry := ScoreEntryType.new()
		entry.recipient_id = player_id
		entry.points = _points[player_id]
		result.entries.append(entry)
	_connector.submit_multiplayer_result(result)

func _build_panel() -> void:
	var panel := PanelContainer.new()
	panel.name = "ExamplePanel"
	var panel_style := StyleBoxFlat.new()
	panel_style.bg_color = Color("#211d38")
	panel_style.border_color = Color("#7756b7")
	panel_style.set_border_width_all(2)
	panel_style.set_corner_radius_all(22)
	panel.add_theme_stylebox_override("panel", panel_style)
	add_child(panel)
	var content := VBoxContainer.new()
	content.add_theme_constant_override("separation", 14)
	panel.add_child(content)
	var title := Label.new()
	title.text = "Minijuego de ejemplo"
	title.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	title.add_theme_font_size_override("font_size", 30)
	content.add_child(title)
	_points_label = Label.new()
	_points_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	_points_label.add_theme_font_size_override("font_size", 20)
	content.add_child(_points_label)
	for data in [["P1", "Ana"], ["P2", "Beto"]]:
		var button := Button.new()
		button.text = "Dar 1 punto a %s" % data[1]
		button.custom_minimum_size = Vector2(300.0, 48.0)
		button.pressed.connect(_on_award_pressed.bind(data[0]))
		content.add_child(button)
	_submit_button = Button.new()
	_submit_button.text = "Cerrar ronda"
	_submit_button.custom_minimum_size = Vector2(300.0, 54.0)
	_submit_button.pressed.connect(_on_submit_pressed)
	content.add_child(_submit_button)
	_update_points_label()

func _layout_panel() -> void:
	if not is_inside_tree():
		return
	var viewport_size := get_viewport_rect().size
	var panel := get_node_or_null("ExamplePanel") as PanelContainer
	if panel == null:
		return
	var panel_size := Vector2(minf(500.0, viewport_size.x - 40.0), minf(420.0, viewport_size.y - 40.0))
	panel.position = (viewport_size - panel_size) * 0.5
	panel.size = panel_size

func _on_round_context_received(context) -> void:
	_round_number = context.round_index + 1
	_total_rounds = context.total_rounds
	_update_points_label()

func _on_award_pressed(player_id: String) -> void:
	_points[player_id] += 1
	_connector.notify_points_awarded(player_id, 1)
	_update_points_label()

func _on_submit_pressed() -> void:
	submit_points(_points["P1"], _points["P2"])

func _update_points_label() -> void:
	if _points_label != null:
		_points_label.text = "Ronda %d / %d   ·   Ana %d   ·   Beto %d" % [_round_number, _total_rounds, _points["P1"], _points["P2"]]
