extends Control
class_name ConsumerExampleIndividualRound

const IndividualLevelResultType = preload("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")

var _connector

func _ready() -> void:
	_connector = get_node("Connector")
	_connector.round_context_received.connect(_on_round_context_received)
	var panel := VBoxContainer.new()
	panel.name = "IndividualPanel"
	panel.add_theme_constant_override("separation", 16)
	panel.set_anchors_preset(Control.PRESET_CENTER)
	panel.position = Vector2(-220.0, -100.0)
	panel.size = Vector2(440.0, 200.0)
	add_child(panel)
	var title := Label.new()
	title.text = "Nivel individual"
	title.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	title.add_theme_font_size_override("font_size", 30)
	panel.add_child(title)
	var pass_button := Button.new()
	pass_button.text = "Marcar nivel aprobado"
	pass_button.custom_minimum_size = Vector2(380.0, 52.0)
	pass_button.pressed.connect(_submit_result.bind(true))
	panel.add_child(pass_button)
	var fail_button := Button.new()
	fail_button.text = "Marcar nivel reprobado"
	fail_button.custom_minimum_size = Vector2(380.0, 52.0)
	fail_button.pressed.connect(_submit_result.bind(false))
	panel.add_child(fail_button)

func submit_result(passed: bool) -> void:
	var result := IndividualLevelResultType.new()
	result.passed = passed
	_connector.submit_individual_result(result)

func _submit_result(passed: bool) -> void:
	submit_result(passed)

func _on_round_context_received(_context) -> void:
	pass
