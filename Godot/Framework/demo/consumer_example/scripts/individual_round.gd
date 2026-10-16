extends Control
class_name ConsumerExampleIndividualRound

const IndividualLevelResultType = preload("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")

var _connector

func _ready() -> void:
	_connector = get_node("Connector")

## Reports a terminal pass/fail result through the public connector contract.
func submit_result(passed: bool):
	if _connector == null:
		return null
	var result := IndividualLevelResultType.new()
	result.passed = passed
	return _connector.submit_individual_result(result)
