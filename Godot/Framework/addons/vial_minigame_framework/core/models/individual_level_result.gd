extends Resource
class_name IndividualLevelResult

const IndividualLevelResultType = preload("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")

## Terminal result for one individual level.

@export var passed: bool = false

func duplicate_snapshot() -> IndividualLevelResultType:
	var snapshot := IndividualLevelResultType.new()
	snapshot.passed = passed
	return snapshot
