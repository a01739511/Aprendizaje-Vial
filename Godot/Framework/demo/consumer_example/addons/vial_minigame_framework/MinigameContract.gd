extends Node
class_name MinigameContract

## Shared input, player seating, team assignment, scoring, and completion signal.
## Install this package in every Godot project at res://addons/vial_minigame_framework/.

signal game_completed(points_by_player: Array[int])
signal turn_started(player_index: int)
signal turn_ended(player_index: int)

enum Seat { TOP_LEFT = 0, TOP_RIGHT = 1, BOTTOM_LEFT = 2, BOTTOM_RIGHT = 3 }

const MIN_PLAYER_COUNT := 2
const MAX_PLAYER_COUNT := 4
const DEFAULT_PLAYER_NAME := "Jugador"
const _PLAYER_SEAT_ORDER: Array[int] = [
	Seat.BOTTOM_RIGHT,
	Seat.BOTTOM_LEFT,
	Seat.TOP_LEFT,
	Seat.TOP_RIGHT,
]

@export var is_turn_based := false

var _player_seats: Array[int] = []
var _player_team_ids: Array[String] = []
var _player_names: Array[String] = []
var _player_character_textures: Array[Texture2D] = []
var _individual_points: Array[int] = []
var _team_points: Dictionary = {}
var _turn_order: Array[int] = []
var _turn_cursor := -1
var _team_mode := false
var _is_completed := false


## Start a game for 2–4 players. Players occupy bottom-right, bottom-left,
## top-left, then top-right. Team mode groups the existing players by column.
## Pass one name per player or an empty array for generic names. Pass one shared
## character texture or one texture per player; an empty array means no character.
func start_game(
		player_count: int,
		team_mode: bool,
		player_names: Array[String] = [],
		character_textures: Array[Texture2D] = []
) -> void:
	if player_count < MIN_PLAYER_COUNT or player_count > MAX_PLAYER_COUNT:
		push_error("Minigames require between 2 and 4 players.")
		return
	if not player_names.is_empty() and player_names.size() != player_count:
		push_error("Provide either no player names or exactly one name per player.")
		return
	if not character_textures.is_empty() and character_textures.size() != 1 and character_textures.size() != player_count:
		push_error("Provide either one shared character texture or one texture per player.")
		return
	var previous_player_index := get_current_player_index()
	if previous_player_index >= 0:
		turn_ended.emit(previous_player_index)

	_player_seats.clear()
	_player_team_ids.clear()
	_player_names.clear()
	_player_character_textures.clear()
	_individual_points.clear()
	_team_points.clear()
	_turn_order.clear()
	_turn_cursor = -1
	_team_mode = team_mode
	_is_completed = false

	for player_index in range(player_count):
		var seat := _PLAYER_SEAT_ORDER[player_index]
		var team_id := _team_for_seat(seat) if team_mode else ""
		var player_name := player_names[player_index].strip_edges() if not player_names.is_empty() else ""
		if player_name.is_empty():
			player_name = DEFAULT_PLAYER_NAME
		_player_seats.append(seat)
		_player_team_ids.append(team_id)
		_player_names.append(player_name)
		if character_textures.size() == 1:
			_player_character_textures.append(character_textures[0])
		elif character_textures.size() == player_count:
			_player_character_textures.append(character_textures[player_index])
		else:
			_player_character_textures.append(null)
		_individual_points.append(0)
		if not team_id.is_empty():
			_team_points[team_id] = 0
		_turn_order.append(player_index)

	_on_game_started()
	if is_turn_based:
		_begin_next_turn()


## Override this hook to build/reset the minigame after the shared state is ready.
func _on_game_started() -> void:
	pass


func get_player_count() -> int:
	return _player_seats.size()


## Return the shared player label, formatted as "Name (J#)".
func get_player_display_name(player_index: int) -> String:
	if not _is_valid_player_index(player_index):
		return ""
	return "%s (J%d)" % [_player_names[player_index], player_index + 1]


func is_team_mode() -> bool:
	return _team_mode


func get_current_player_index() -> int:
	if not is_turn_based or _is_completed or _turn_cursor < 0 or _turn_order.is_empty():
		return -1
	return _turn_order[_turn_cursor]


## End this turn and begin the next player in the shared player order.
func advance_turn() -> void:
	if _is_completed or not is_turn_based or _turn_order.is_empty():
		return
	_begin_next_turn()


func get_player_seat(player_index: int) -> int:
	if not _is_valid_player_index(player_index):
		return -1
	return _player_seats[player_index]


## Return the character texture supplied for a player, or null when none was
## supplied. This keeps character assets in the shared game-start input.
func get_player_character_texture(player_index: int) -> Texture2D:
	if not _is_valid_player_index(player_index):
		return null
	return _player_character_textures[player_index]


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


func get_player_team_id(player_index: int) -> String:
	if not _is_valid_player_index(player_index):
		return ""
	return _player_team_ids[player_index]


func get_player_points(player_index: int) -> int:
	if not _is_valid_player_index(player_index):
		return 0
	if _team_mode:
		return int(_team_points.get(_player_team_ids[player_index], 0))
	return _individual_points[player_index]


## Add one point to the player, or to their column's shared team.
func award_point(player_index: int) -> void:
	if _is_completed or not _is_valid_player_index(player_index):
		return
	if _team_mode:
		var team_id := _player_team_ids[player_index]
		_team_points[team_id] = int(_team_points.get(team_id, 0)) + 1
	else:
		_individual_points[player_index] += 1


## Finish once and emit one score for every player, preserving player order.
## Teammates each receive their shared team total in the emitted array.
func complete_game() -> void:
	if _is_completed or _player_seats.is_empty():
		return
	var current_player_index := get_current_player_index()
	_is_completed = true
	_turn_cursor = -1
	if current_player_index >= 0:
		turn_ended.emit(current_player_index)
	var points_by_player: Array[int] = []
	for player_index in range(_player_seats.size()):
		points_by_player.append(get_player_points(player_index))
	game_completed.emit(points_by_player)


func _begin_next_turn() -> void:
	if _is_completed or _turn_order.is_empty():
		return
	if _turn_cursor >= 0:
		turn_ended.emit(_turn_order[_turn_cursor])
	_turn_cursor = (_turn_cursor + 1) % _turn_order.size()
	turn_started.emit(_turn_order[_turn_cursor])


func _team_for_seat(seat: int) -> String:
	if seat == Seat.TOP_LEFT or seat == Seat.BOTTOM_LEFT:
		return "left"
	return "right"


func _is_valid_player_index(player_index: int) -> bool:
	return player_index >= 0 and player_index < _player_seats.size()
