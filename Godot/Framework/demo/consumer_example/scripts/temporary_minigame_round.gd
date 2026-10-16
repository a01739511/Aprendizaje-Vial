extends Control
class_name TemporaryMinigameRound

const DemoRoundEvaluatorType = preload("res://scripts/demo_round_evaluator.gd")
const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const IndividualLevelResultType = preload("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")

@export var game_title := "Minijuego temporal"
@export_multiline var temporary_note := "Plantilla provisional. Aquí se integrará la lógica del minijuego final."

var _connector

func _ready() -> void:
	mouse_filter = Control.MOUSE_FILTER_IGNORE
	_connector = get_node_or_null("Connector")
	var title := Label.new()
	title.name = "TemporaryGameTitle"
	title.set_anchors_preset(Control.PRESET_TOP_WIDE)
	title.offset_top = 78.0
	title.offset_bottom = 106.0
	title.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	title.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	title.text = game_title.to_upper()
	title.add_theme_font_size_override("font_size", 19)
	title.add_theme_color_override("font_color", Color("#4f286a"))
	title.mouse_filter = Control.MOUSE_FILTER_IGNORE
	add_child(title)
	var note := Label.new()
	note.name = "TemporaryGameNote"
	note.set_anchors_preset(Control.PRESET_TOP_WIDE)
	note.offset_top = 104.0
	note.offset_bottom = 126.0
	note.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	note.text = temporary_note
	note.add_theme_font_size_override("font_size", 11)
	note.add_theme_color_override("font_color", Color("#735f7d"))
	note.mouse_filter = Control.MOUSE_FILTER_IGNORE
	add_child(note)

## The temporary minigame evaluates its own scores and submits final cup points.
func submit_internal_scores(scores_by_recipient: Dictionary):
	if _connector == null:
		return null
	var context = _connector.get_round_context()
	if context == null or context.individual_mode:
		return null
	var result: MultiplayerRoundResultType = DemoRoundEvaluatorType.result_from_internal_scores(
		context.score_recipient_ids,
		scores_by_recipient
	)
	return null if result == null else _connector.submit_multiplayer_result(result)

func submit_individual_result(passed: bool):
	if _connector == null:
		return null
	var result := IndividualLevelResultType.new()
	result.passed = passed
	return _connector.submit_individual_result(result)
