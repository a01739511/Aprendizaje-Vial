extends Node2D
class_name PS42Consumer

const RoundContextType = preload("res://addons/vial_minigame_framework/core/models/round_context.gd")

signal round_started(context: RoundContextType)

var _last_context: RoundContextType

func _ready() -> void:
	var connector = get_node_or_null("Connector")
	if connector != null:
		connector.round_context_received.connect(_on_round_context_received)

## Public example hook for game-specific setup.
func get_last_round_context() -> RoundContextType:
	return _last_context

func _on_round_context_received(context: RoundContextType) -> void:
	_last_context = context
	round_started.emit(context)
