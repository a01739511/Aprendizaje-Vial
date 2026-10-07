extends Node
class_name ActivityHost

const ActivityConfig = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const MinigameDefinition = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const RoundContext = preload("res://addons/vial_minigame_framework/core/models/round_context.gd")
const MinigameConnector = preload("res://addons/vial_minigame_framework/connector/minigame_connector.gd")
const MultiplayerRoundResult = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const ActivityStartResult = preload("res://addons/vial_minigame_framework/core/models/activity_start_result.gd")
const ActivityScoreboard = preload("res://addons/vial_minigame_framework/core/models/activity_scoreboard.gd")
const ScoreTotal = preload("res://addons/vial_minigame_framework/core/models/score_total.gd")
const RoundRecap = preload("res://addons/vial_minigame_framework/core/models/round_recap.gd")
const PodiumEntry = preload("res://addons/vial_minigame_framework/core/models/podium_entry.gd")
const PodiumResult = preload("res://addons/vial_minigame_framework/core/models/podium_result.gd")
const IndividualLevelResult = preload("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")
const RewardAssignment = preload("res://addons/vial_minigame_framework/core/models/reward_assignment.gd")
const PodiumView = preload("res://addons/vial_minigame_framework/ui/podium_view.gd")
const PODIUM_VIEW_SCENE = preload("res://addons/vial_minigame_framework/ui/podium_view.tscn")
const RoundRecapViewType = preload("res://addons/vial_minigame_framework/ui/round_recap_view.gd")
const ROUND_RECAP_VIEW_SCENE = preload("res://addons/vial_minigame_framework/ui/round_recap_view.tscn")
const IndividualResultView = preload("res://addons/vial_minigame_framework/ui/individual_result_view.gd")
const INDIVIDUAL_RESULT_VIEW_SCENE = preload("res://addons/vial_minigame_framework/ui/individual_result_view.tscn")

const CONNECTOR_GROUP := "vial_minigame_connector"

signal multiplayer_round_result_received(result: MultiplayerRoundResult)
signal round_completed(result: MultiplayerRoundResult)
signal activity_completed(final_scores: ActivityScoreboard)
signal individual_result_received(result: IndividualLevelResult)
signal individual_level_completed(result: IndividualLevelResult)
signal turn_requested
signal active_player_changed(player_id: String)
signal activity_cancelled
signal home_requested
signal reward_points_assigned(assignment: RewardAssignment)
signal round_recap_presented(view: RoundRecapViewType)

var _active_scene: Node
var _active_connector: MinigameConnector
var _active_config: ActivityConfig
var _active_definition: MinigameDefinition
var _active_scoreboard: ActivityScoreboard
var _current_round_scores: ActivityScoreboard
var _last_round_recap: RoundRecap
var _last_podium: PodiumResult
var _individual_result: IndividualLevelResult
var _home_hold_control: Control
var _shared_shell: Control
var _round_recap_view: RoundRecapViewType
var _current_round_index := 0
var _round_result_accepted := false
var _round_completed := false
var _recap_completed := false
var _activity_completed := false
var _activity_cancelled := false
var _home_request_emitted := false
var _reward_progress_reported := false
var _active_player_index := -1

## Instantiates the configured minigame scene and discovers its one connector.
## The scene root remains free to be Node2D, Control, or another game node.
func start_activity(config: ActivityConfig) -> ActivityStartResult:
	var validation_result := _validate_activity_config(config)
	if not validation_result.success:
		return validation_result
	var round_index := config.round_index
	var definition := config.get_round_definition(round_index)
	if definition == null or definition.scene == null:
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "The starting round definition is incomplete.")
	var instance = definition.scene.instantiate()
	var connector = _find_connector(instance)
	if connector == null:
		instance.free()
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "The minigame scene has no unique connector.")
	add_child(instance)
	_active_config = config
	_active_definition = definition
	_current_round_index = round_index
	_active_scene = instance
	_active_connector = connector
	_active_scoreboard = _create_initial_scoreboard(config)
	_current_round_scores = _create_initial_scoreboard(config)
	_last_round_recap = null
	_last_podium = null
	_individual_result = null
	_round_result_accepted = false
	_round_completed = false
	_recap_completed = false
	_activity_completed = false
	_activity_cancelled = false
	_home_request_emitted = false
	_reward_progress_reported = false
	_active_player_index = _initial_active_player_index()
	_active_connector.multiplayer_result_submitted.connect(_on_multiplayer_result_submitted)
	_active_connector.individual_result_submitted.connect(_on_individual_result_submitted)
	_active_connector.reward_notification_requested.connect(_on_reward_notification_requested)
	_active_connector.next_turn_requested.connect(_on_next_turn_requested)
	get_home_hold_control()
	call_deferred("_deliver_round_context")
	return _success("Activity started.")

## Public access to the active scene's connector.
func get_active_connector() -> MinigameConnector:
	return _active_connector

## Returns the home-button edge configured by the active minigame.
func get_home_edge() -> int:
	if _active_definition == null:
		return MinigameDefinition.HomeEdge.TOP
	match _active_definition.home_edge:
		MinigameDefinition.HomeEdge.TOP, MinigameDefinition.HomeEdge.RIGHT, MinigameDefinition.HomeEdge.BOTTOM, MinigameDefinition.HomeEdge.LEFT:
			return _active_definition.home_edge
	return MinigameDefinition.HomeEdge.TOP

## Returns the one persistent home hold control owned by the Host.
func get_home_hold_control() -> Control:
	if is_instance_valid(_home_hold_control):
		return _home_hold_control
	var home_scene = load("res://addons/vial_minigame_framework/ui/home_hold_control.tscn")
	if home_scene == null:
		return null
	_home_hold_control = home_scene.instantiate() as Control
	if _home_hold_control == null:
		return null
	add_child(_home_hold_control)
	_home_hold_control.call("bind_to_host", self)
	return _home_hold_control

## Registers the one shared visual shell owned by the consuming project.
func set_shared_shell(shell: Control) -> void:
	_shared_shell = shell

func get_shared_shell() -> Control:
	return _shared_shell

## Returns the activity-owned accumulated totals, initialized at zero.
func get_accumulated_scores() -> ActivityScoreboard:
	if _active_scoreboard == null:
		return null
	return _active_scoreboard.duplicate_snapshot()

## Returns the accepted individual level result, if this is an individual activity.
func get_individual_result() -> IndividualLevelResult:
	if _individual_result == null:
		return null
	return _individual_result.duplicate_snapshot()

## Creates the minimal individual result surface after terminal acceptance.
func create_individual_result_view() -> IndividualResultView:
	if _active_config == null or not _active_config.is_individual_mode() or _individual_result == null:
		return null
	var view := INDIVIDUAL_RESULT_VIEW_SCENE.instantiate() as IndividualResultView
	view.render(_individual_result)
	return view

## Returns the current round's local scores, separate from the cup total.
func get_current_round_scores() -> ActivityScoreboard:
	if _current_round_scores == null:
		return null
	return _current_round_scores.duplicate_snapshot()

## Returns the completed round's previous, local, and new score snapshots.
func get_round_recap() -> RoundRecap:
	if _last_round_recap == null:
		return null
	return _last_round_recap.duplicate_snapshot()

## Returns the visible shared recap while the next round is waiting to begin.
func get_round_recap_view() -> RoundRecapViewType:
	if not is_instance_valid(_round_recap_view):
		return null
	return _round_recap_view

## Returns whether the active round has accepted its complete result.
func is_round_complete() -> bool:
	return _round_completed

## Returns whether every configured round has completed.
func is_activity_complete() -> bool:
	return _activity_completed

## Returns whether the Host cancellation boundary has been triggered.
func is_activity_cancelled() -> bool:
	return _activity_cancelled

## Requests the external flow to leave a completed activity, preserving its result.
## While active, the same home action cancels and discards the activity.
func request_home() -> ActivityStartResult:
	if _activity_cancelled:
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "The activity is already cancelled.")
	if _activity_completed:
		if _home_request_emitted:
			return _failure(ActivityStartResult.Code.INVALID_CONFIG, "Home was already requested.")
		_home_request_emitted = true
		home_requested.emit()
		return _success("Home requested.")
	return cancel_activity()

## Marks the activity cancelled and discards its score and progression state.
func cancel_activity() -> ActivityStartResult:
	if _activity_cancelled or _activity_completed:
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "The activity is already terminal.")
	_activity_cancelled = true
	_active_scoreboard = null
	_current_round_scores = null
	_last_round_recap = null
	_last_podium = null
	_individual_result = null
	_round_result_accepted = true
	_round_completed = false
	_recap_completed = false
	_activity_completed = false
	_current_round_index = 0
	_dismiss_round_recap_view()
	activity_cancelled.emit()
	return _success("Activity cancelled.")

## Returns the Host-selected active player, or empty when turns are disabled.
func get_active_player_id() -> String:
	if _active_config == null or _active_player_index < 0 or _active_player_index >= _active_config.player_inputs.size():
		return ""
	return _active_config.player_inputs[_active_player_index].player_id

## Returns the ordered podium only after the multiplayer cup is complete.
func get_podium() -> PodiumResult:
	if not _activity_completed or _last_podium == null:
		return null
	return _last_podium.duplicate_snapshot()

## Creates the shared Godot podium component from the completed podium model.
func create_podium_view() -> PodiumView:
	if not _activity_completed or _last_podium == null:
		return null
	var view := PODIUM_VIEW_SCENE.instantiate() as PodiumView
	view.render(_last_podium)
	return view

## Closes the current round recap so the Host may load the next round.
func complete_round_recap() -> ActivityStartResult:
	if _active_config == null or not _round_completed or _last_round_recap == null:
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "The current round has no pending recap.")
	if _recap_completed:
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "The current round recap is already complete.")
	_recap_completed = true
	_dismiss_round_recap_view()
	return _success("Round recap completed.")

func advance_to_next_round() -> ActivityStartResult:
	if _active_config == null or _active_definition == null:
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "No active activity can advance.")
	if _activity_cancelled:
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "The activity is cancelled.")
	if _activity_completed:
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "The activity is already complete.")
	if not _round_completed:
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "The current round has no submitted result.")
	if not _recap_completed:
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "The current round recap is still pending.")
	var next_index := _current_round_index + 1
	var next_definition := _active_config.get_round_definition(next_index)
	if next_definition == null or next_definition.scene == null:
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "The next round definition is incomplete.")
	var next_scene = next_definition.scene.instantiate()
	var next_connector = _find_connector(next_scene)
	if next_connector == null:
		next_scene.free()
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "The next round scene has no unique connector.")
	if is_instance_valid(_active_scene):
		_active_scene.free()
	_active_definition = next_definition
	_current_round_index = next_index
	_active_scene = next_scene
	_active_connector = next_connector
	_current_round_scores = _create_initial_scoreboard(_active_config)
	_last_round_recap = null
	_last_podium = null
	_round_result_accepted = false
	_round_completed = false
	_recap_completed = false
	_activity_completed = false
	_activity_cancelled = false
	_home_request_emitted = false
	_reward_progress_reported = false
	_active_player_index = _initial_active_player_index()
	add_child(_active_scene)
	_active_connector.multiplayer_result_submitted.connect(_on_multiplayer_result_submitted)
	_active_connector.individual_result_submitted.connect(_on_individual_result_submitted)
	_active_connector.reward_notification_requested.connect(_on_reward_notification_requested)
	_active_connector.next_turn_requested.connect(_on_next_turn_requested)
	if _shared_shell != null and _shared_shell.has_method("bind_to_host"):
		_shared_shell.bind_to_host(self)
	call_deferred("_deliver_round_context")
	return _success("Advanced to next round.")

## Composes the shared visible label from roster name and stable player number.
func get_active_player_ids() -> Array[String]:
	var player_ids: Array[String] = []
	if _active_config == null or _active_config.is_individual_mode():
		return player_ids
	for player in _active_config.player_inputs:
		player_ids.append(player.player_id)
	return player_ids

## Returns whether the active activity uses the individual shell mode.
func is_individual_activity() -> bool:
	return _active_config != null and _active_config.is_individual_mode()

## Returns the stable seat assigned to a present multiplayer player.
func get_player_seat(player_id: String) -> int:
	if _active_config == null:
		return ActivityConfig.Seat.INVALID
	return _active_config.get_player_seat(player_id)

## Returns the shared column team for a present multiplayer player.
func get_player_team(player_id: String) -> int:
	if _active_config == null:
		return ActivityConfig.Team.NONE
	return _active_config.get_player_team(player_id)

## Returns the recipient ID used by the shared scoreboard for a player.
func get_score_recipient_id(player_id: String) -> String:
	if _active_config == null:
		return ""
	if not _active_config.team_mode:
		return player_id
	return _active_config.get_team_recipient_id(_active_config.get_player_team(player_id))

func is_team_mode() -> bool:
	return _active_config != null and _active_config.team_mode

func get_seat_rotation(seat: int) -> float:
	if _active_config == null:
		return 0.0
	return _active_config.get_seat_rotation(seat)

func get_seat_inward_direction(seat: int) -> Vector2:
	if _active_config == null:
		return Vector2.ZERO
	return _active_config.get_seat_inward_direction(seat)

func get_player_display_name(player_id: String) -> String:
	if _active_config == null or _active_config.is_individual_mode():
		return ""
	for index in _active_config.player_inputs.size():
		var player = _active_config.player_inputs[index]
		if player.player_id != player_id:
			continue
		var name: String = str(player.player_name).strip_edges()
		if name.is_empty():
			name = "Jugador"
		return "%s (J%d)" % [name, index + 1]
	return ""

## Resolves a player's own texture, falling back to the activity texture.
func get_player_character_texture(player_id: String) -> Texture2D:
	if _active_config == null:
		return null
	for player in _active_config.player_inputs:
		if player.player_id != player_id:
			continue
		var individual_texture: Texture2D = player.character_texture
		if individual_texture != null:
			return individual_texture
		return _active_config.shared_character_texture
	return null

## Emits a visual reward assignment without changing the authoritative score.
## The completed round result remains the only score submission boundary.
func _apply_reward_notification(player_id: String, points: int = 1) -> bool:
	if _active_config == null or _active_config.is_individual_mode() or points <= 0:
		return false
	if _activity_cancelled or _activity_completed or _round_completed or _round_result_accepted:
		return false
	if _active_config.get_player_seat(player_id) == ActivityConfig.Seat.INVALID:
		return false
	_reward_progress_reported = true
	_emit_reward_assignment(player_id, points)
	return true

func _find_connector(scene: Node) -> MinigameConnector:
	var candidates: Array[Node] = []
	if scene.is_in_group(CONNECTOR_GROUP):
		candidates.append(scene)
	for node in scene.find_children("*", "", true, false):
		if node.is_in_group(CONNECTOR_GROUP):
			candidates.append(node)
	if candidates.size() != 1:
		return null
	var connector: MinigameConnector = candidates[0] as MinigameConnector
	return connector

func _deliver_round_context() -> void:
	if _active_connector == null or _active_config == null:
		return
	var context := RoundContext.new()
	context.activity_id = _active_config.activity_id
	context.game_id = _active_definition.game_id
	context.round_index = _current_round_index
	context.total_rounds = _active_config.get_round_count()
	context.uses_turns = _active_definition.uses_turns
	context.active_player_id = get_active_player_id()
	_active_connector.begin_round(context)

func _on_next_turn_requested() -> void:
	if _active_definition == null or not _active_definition.uses_turns or _active_config == null or _active_config.is_individual_mode() or _active_config.player_inputs.is_empty() or _round_completed or _activity_completed or _activity_cancelled:
		return
	_active_player_index = (_active_player_index + 1) % _active_config.player_inputs.size()
	var active_player_id := get_active_player_id()
	_active_connector.publish_active_player(active_player_id)
	active_player_changed.emit(active_player_id)
	turn_requested.emit()

func _on_reward_notification_requested(player_id: String, points: int) -> void:
	_apply_reward_notification(player_id, points)

func _initial_active_player_index() -> int:
	if _active_config == null or _active_definition == null or not _active_definition.uses_turns or _active_config.is_individual_mode() or _active_config.player_inputs.is_empty():
		return -1
	return 0

func _on_multiplayer_result_submitted(result: MultiplayerRoundResult) -> void:
	if _round_result_accepted or _activity_cancelled:
		return
	if not _is_valid_multiplayer_result(result):
		return
	_round_result_accepted = true
	var previous_accumulated := _active_scoreboard.duplicate_snapshot()
	if _active_scoreboard != null:
		_apply_result_to_scoreboard(_active_scoreboard, result)
	if _current_round_scores != null:
		_apply_result_to_scoreboard(_current_round_scores, result)
	if not _reward_progress_reported:
		_emit_reward_assignments(result)
	var recap := RoundRecap.new()
	recap.accumulated_before = previous_accumulated
	recap.round_scores = _current_round_scores.duplicate_snapshot()
	recap.accumulated_after = _active_scoreboard.duplicate_snapshot()
	_last_round_recap = recap
	_round_completed = true
	if _active_config != null and _current_round_index + 1 >= _active_config.get_round_count():
		_activity_completed = true
		_last_podium = _build_podium()
	multiplayer_round_result_received.emit(result)
	round_completed.emit(result)
	if _activity_completed:
		activity_completed.emit(_active_scoreboard.duplicate_snapshot())
	else:
		_present_round_recap()

func _present_round_recap() -> void:
	if _active_config == null or _last_round_recap == null or _current_round_index + 1 >= _active_config.get_round_count():
		return
	if _round_recap_view != null and is_instance_valid(_round_recap_view):
		return
	if _shared_shell == null or not is_instance_valid(_shared_shell):
		return
	var visual_parent := _shared_shell.get_parent()
	if visual_parent == null:
		return
	var view := ROUND_RECAP_VIEW_SCENE.instantiate() as RoundRecapViewType
	if view == null:
		return
	var recipient_names: Dictionary = {}
	for recipient_id in _last_round_recap.accumulated_after.get_recipient_ids():
		recipient_names[recipient_id] = _get_recipient_display_name(recipient_id)
	view.render(_last_round_recap, recipient_names, _current_round_index + 1, _active_config.get_round_count())
	visual_parent.add_child(view)
	_round_recap_view = view
	view.continue_pressed.connect(_on_round_recap_continue_pressed)
	round_recap_presented.emit(view)

func _get_recipient_display_name(recipient_id: String) -> String:
	if _active_config == null:
		return recipient_id
	if _active_config.team_mode:
		if recipient_id == ActivityConfig.TEAM_RECIPIENT_LEFT_ID:
			return "Equipo izquierdo"
		if recipient_id == ActivityConfig.TEAM_RECIPIENT_RIGHT_ID:
			return "Equipo derecho"
		return recipient_id
	var player_name := get_player_display_name(recipient_id)
	return recipient_id if player_name.is_empty() else player_name

func _on_round_recap_continue_pressed() -> void:
	var recap_result := complete_round_recap()
	if not recap_result.success:
		return
	advance_to_next_round()

func _dismiss_round_recap_view() -> void:
	if is_instance_valid(_round_recap_view):
		_round_recap_view.queue_free()
	_round_recap_view = null

func _emit_reward_assignments(result: MultiplayerRoundResult) -> void:
	if _active_config == null or _active_config.is_individual_mode():
		return
	if _active_config.team_mode:
		for entry in result.entries:
			if entry.points <= 0:
				continue
			for player in _active_config.player_inputs:
				var team_id := _active_config.get_team_recipient_id(_active_config.get_player_team(player.player_id))
				if team_id == entry.recipient_id:
					_emit_reward_assignment(player.player_id, entry.points)
		return
	for entry in result.entries:
		if entry.points > 0:
			_emit_reward_assignment(entry.recipient_id, entry.points)

func _emit_reward_assignment(player_id: String, points: int) -> void:
	var assignment := RewardAssignment.new()
	assignment.player_id = player_id
	assignment.points = points
	assignment.character_texture = get_player_character_texture(player_id)
	reward_points_assigned.emit(assignment)

func _on_individual_result_submitted(result: IndividualLevelResult) -> void:
	if result == null or _active_config == null or not _active_config.is_individual_mode() or _individual_result != null or _activity_cancelled:
		return
	_individual_result = result.duplicate_snapshot()
	individual_result_received.emit(_individual_result.duplicate_snapshot())
	_activity_completed = true
	individual_level_completed.emit(_individual_result.duplicate_snapshot())

func _build_podium() -> PodiumResult:
	if _active_config == null or _active_config.is_individual_mode() or _active_scoreboard == null:
		return null
	var entries: Array[PodiumEntry] = []
	if _active_config.team_mode:
		for total in _active_scoreboard.totals:
			entries.append(_create_team_podium_entry(total))
	else:
		for total in _active_scoreboard.totals:
			entries.append(_create_player_podium_entry(total))
	var ordered_entries := _sort_podium_entries(entries)
	var rank := 1
	for index in ordered_entries.size():
		if index > 0 and ordered_entries[index].points < ordered_entries[index - 1].points:
			rank = index + 1
		ordered_entries[index].rank = rank
	var podium := PodiumResult.new()
	podium.entries = ordered_entries
	return podium

func _create_player_podium_entry(total: ScoreTotal) -> PodiumEntry:
	var entry := PodiumEntry.new()
	entry.recipient_id = total.recipient_id
	entry.display_name = get_player_display_name(total.recipient_id)
	entry.points = total.points
	entry.member_ids.append(total.recipient_id)
	entry.member_names.append(entry.display_name)
	entry.is_team = false
	return entry

func _create_team_podium_entry(total: ScoreTotal) -> PodiumEntry:
	var entry := PodiumEntry.new()
	entry.recipient_id = total.recipient_id
	entry.display_name = "Equipo derecha" if total.recipient_id == ActivityConfig.TEAM_RECIPIENT_RIGHT_ID else "Equipo izquierda"
	entry.points = total.points
	entry.is_team = true
	for player in _active_config.player_inputs:
		var player_team := _active_config.get_player_team(player.player_id)
		if _active_config.get_team_recipient_id(player_team) != total.recipient_id:
			continue
		entry.member_ids.append(player.player_id)
		entry.member_names.append(get_player_display_name(player.player_id))
	return entry

func _sort_podium_entries(entries: Array[PodiumEntry]) -> Array[PodiumEntry]:
	var ordered: Array[PodiumEntry] = []
	for entry in entries:
		var insertion_index := 0
		while insertion_index < ordered.size() and ordered[insertion_index].points >= entry.points:
			insertion_index += 1
		ordered.insert(insertion_index, entry)
	return ordered

func _is_valid_multiplayer_result(result: MultiplayerRoundResult) -> bool:
	if result == null or _active_config == null or _active_config.is_individual_mode() or _active_scoreboard == null:
		return false
	var expected_ids := _active_scoreboard.get_recipient_ids()
	if result.entries.size() != expected_ids.size():
		return false
	var seen: Dictionary = {}
	for entry in result.entries:
		if entry == null or entry.points < 0:
			return false
		if _active_scoreboard.get_total(entry.recipient_id) == null or seen.has(entry.recipient_id):
			return false
		seen[entry.recipient_id] = true
	return seen.size() == expected_ids.size()

func _apply_result_to_scoreboard(scoreboard: ActivityScoreboard, result: MultiplayerRoundResult) -> void:
	for entry in result.entries:
		var total = scoreboard.get_total(entry.recipient_id)
		if total != null:
			total.points += entry.points

func _create_initial_scoreboard(config: ActivityConfig) -> ActivityScoreboard:
	if config.is_individual_mode():
		return null
	var scoreboard := ActivityScoreboard.new()
	if config.team_mode:
		_append_zero_total(scoreboard, ActivityConfig.TEAM_RECIPIENT_RIGHT_ID)
		_append_zero_total(scoreboard, ActivityConfig.TEAM_RECIPIENT_LEFT_ID)
		return scoreboard
	for player in config.player_inputs:
		_append_zero_total(scoreboard, player.player_id)
	return scoreboard

func _append_zero_total(scoreboard: ActivityScoreboard, recipient_id: String) -> void:
	var total := ScoreTotal.new()
	total.recipient_id = recipient_id
	total.points = 0
	scoreboard.totals.append(total)

func _validate_activity_config(config: ActivityConfig) -> ActivityStartResult:
	if config == null or config.activity_id.strip_edges().is_empty():
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "ActivityConfig requires an activity_id.")
	var definition := config.get_round_definition(config.round_index)
	if definition == null or definition.game_id.strip_edges().is_empty() or definition.scene == null:
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "ActivityConfig requires a complete MinigameDefinition.")
	var player_ids: Dictionary = {}
	for player in config.player_inputs:
		if player == null:
			return _failure(ActivityStartResult.Code.INVALID_ROSTER, "Player inputs cannot be null.")
		var player_id: String = str(player.player_id).strip_edges()
		if player_id.is_empty() or player_ids.has(player_id):
			return _failure(ActivityStartResult.Code.INVALID_ROSTER, "Player IDs must be present and unique.")
		player_ids[player_id] = true
	if config.is_individual_mode():
		if config.player_inputs.size() != 1:
			return _failure(ActivityStartResult.Code.INVALID_ROSTER, "Individual activities require exactly one player.")
	else:
		if not config.is_valid_player_count(config.player_inputs.size()):
			return _failure(ActivityStartResult.Code.INVALID_ROSTER, "Multiplayer activities require 2 to 4 players.")
		for player in config.player_inputs:
			if str(player.player_name).strip_edges().is_empty():
				return _failure(ActivityStartResult.Code.INVALID_ROSTER, "Multiplayer players require a name.")
	return _success("ActivityConfig is valid.")

func _success(message: String) -> ActivityStartResult:
	var result := ActivityStartResult.new()
	result.success = true
	result.code = ActivityStartResult.Code.OK
	result.message = message
	return result

func _failure(code: int, message: String) -> ActivityStartResult:
	var result := ActivityStartResult.new()
	result.success = false
	result.code = code
	result.message = message
	return result
