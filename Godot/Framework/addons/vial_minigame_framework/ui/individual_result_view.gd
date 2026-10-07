extends Control
class_name IndividualResultView

const IndividualLevelResult = preload("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")

var _result_label: Label
var _result: IndividualLevelResult

func _ready() -> void:
	_result_label = get_node_or_null("ResultLabel") as Label

## Displays only the terminal result for an individual level.
func render(result: IndividualLevelResult) -> void:
	_result = result.duplicate_snapshot() if result != null else null
	if _result_label == null:
		_result_label = get_node_or_null("ResultLabel") as Label
	if _result_label == null:
		return
	_result_label.text = "Nivel aprobado" if _result != null and _result.passed else "Nivel reprobado"

func get_visible_text() -> String:
	if _result_label == null:
		_result_label = get_node_or_null("ResultLabel") as Label
	if _result_label == null:
		return ""
	return _result_label.text

func get_result() -> IndividualLevelResult:
	if _result == null:
		return null
	return _result.duplicate_snapshot()
