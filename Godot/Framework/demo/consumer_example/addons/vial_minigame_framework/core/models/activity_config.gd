extends Resource
class_name ActivityConfig

## Minimal Host input for the first vertical slice.

const PlayerInput = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const MinigameDefinition = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")

const MIN_MULTIPLAYER_PLAYERS := 2
const MAX_MULTIPLAYER_PLAYERS := 4

enum Seat {
	INVALID = -1,
	BOTTOM_RIGHT = 0,
	BOTTOM_LEFT = 1,
	TOP_LEFT = 2,
	TOP_RIGHT = 3,
}

enum Team {
	NONE = -1,
	LEFT = 0,
	RIGHT = 1,
}

enum Mode {
	MULTIPLAYER = 0,
	INDIVIDUAL = 1,
}

## Stable accumulated-score recipient IDs for the column teams.
## RIGHT contains J1/J4; LEFT contains J2/J3, using only present players.
const TEAM_RECIPIENT_LEFT_ID := "TEAM_LEFT"
const TEAM_RECIPIENT_RIGHT_ID := "TEAM_RIGHT"

const PLAYER_SEAT_ORDER: Array[int] = [
	Seat.BOTTOM_RIGHT,
	Seat.BOTTOM_LEFT,
	Seat.TOP_LEFT,
	Seat.TOP_RIGHT,
]

@export var activity_id: String = ""
@export var definition: MinigameDefinition
@export var round_index: int = 0
@export var total_rounds: int = 1
@export var rounds: Array[MinigameDefinition] = []
@export var player_inputs: Array[PlayerInput] = []
@export var team_mode: bool = false
@export var shared_character_texture: Texture2D
## Optional game-owned fallback image for multiplayer corner buttons.
@export var shared_corner_action_texture: Texture2D
## Optional fallback symbol shown in the center of multiplayer corner buttons.
@export var shared_corner_action_icon_texture: Texture2D
@export var mode: int = Mode.MULTIPLAYER
## Platform context passed through to each minigame round.
@export var level: int = 1
@export var difficulty: String = "default"
@export var activity_seed: int = 0
@export var place_id: String = ""

func _init() -> void:
	pass

## Stores a typed multiplayer roster when its count is supported.
func set_player_roster(roster: Array[PlayerInput]) -> bool:
	if not is_valid_player_count(roster.size()):
		return false
	player_inputs = roster.duplicate()
	mode = Mode.MULTIPLAYER
	return true

## Stores exactly one player for an individual level; the name may be empty.
func set_individual_roster(roster: Array[PlayerInput]) -> bool:
	if roster.size() != 1:
		return false
	player_inputs = roster.duplicate()
	team_mode = false
	mode = Mode.INDIVIDUAL
	return true

func is_individual_mode() -> bool:
	return mode == Mode.INDIVIDUAL

func get_round_definition(index: int) -> MinigameDefinition:
	if not rounds.is_empty():
		if index < 0 or index >= rounds.size():
			return null
		return rounds[index]
	if index == 0:
		return definition
	return null

func get_round_count() -> int:
	if not rounds.is_empty():
		return rounds.size()
	return total_rounds

## Public count rule for multiplayer ActivityConfig input.
func is_valid_player_count(player_count: int) -> bool:
	return player_count >= MIN_MULTIPLAYER_PLAYERS and player_count <= MAX_MULTIPLAYER_PLAYERS

## Returns the stable enum seat for a roster player, or INVALID when absent.
func get_player_seat(player_id: String) -> int:
	if is_individual_mode():
		return Seat.INVALID
	for index in player_inputs.size():
		if player_inputs[index].player_id == player_id:
			var configured_seat: int = player_inputs[index].seat
			if configured_seat != Seat.INVALID:
				return configured_seat if configured_seat in PLAYER_SEAT_ORDER else Seat.INVALID
			return PLAYER_SEAT_ORDER[index]
	return Seat.INVALID

## Returns the column team for a present player, or NONE when disabled/absent.
func get_player_team(player_id: String) -> int:
	if is_individual_mode() or not team_mode:
		return Team.NONE
	for index in player_inputs.size():
		if player_inputs[index].player_id != player_id:
			continue
		var configured_team: int = player_inputs[index].team
		if configured_team != Team.NONE:
			return configured_team if configured_team in [Team.LEFT, Team.RIGHT] else Team.NONE
		var seat := get_player_seat(player_id)
		if seat == Seat.BOTTOM_RIGHT or seat == Seat.TOP_RIGHT:
			return Team.RIGHT
		if seat == Seat.BOTTOM_LEFT or seat == Seat.TOP_LEFT:
			return Team.LEFT
		return Team.NONE
	return Team.NONE

func get_team_recipient_id(team: int) -> String:
	if team == Team.LEFT:
		return TEAM_RECIPIENT_LEFT_ID
	if team == Team.RIGHT:
		return TEAM_RECIPIENT_RIGHT_ID
	return ""

## Shared orientation helpers for game-specific corner UI.
func get_seat_rotation(seat: int) -> float:
	match seat:
		Seat.TOP_LEFT:
			return deg_to_rad(135.0)
		Seat.TOP_RIGHT:
			return deg_to_rad(-135.0)
		Seat.BOTTOM_LEFT:
			return deg_to_rad(45.0)
		Seat.BOTTOM_RIGHT:
			return deg_to_rad(-45.0)
	return 0.0

func get_seat_inward_direction(seat: int) -> Vector2:
	match seat:
		Seat.TOP_LEFT:
			return Vector2(1.0, 1.0).normalized()
		Seat.TOP_RIGHT:
			return Vector2(-1.0, 1.0).normalized()
		Seat.BOTTOM_LEFT:
			return Vector2(1.0, -1.0).normalized()
		Seat.BOTTOM_RIGHT:
			return Vector2(-1.0, -1.0).normalized()
	return Vector2.ZERO
