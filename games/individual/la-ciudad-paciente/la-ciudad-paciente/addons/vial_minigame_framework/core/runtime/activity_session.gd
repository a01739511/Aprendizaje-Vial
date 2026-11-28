extends RefCounted
class_name ActivitySession

## Owns activity state and scoring without scene nodes or presentation.

const ActivityConfig = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const MinigameDefinition = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const MultiplayerRoundResult = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const SubmissionReceiptType = preload("res://addons/vial_minigame_framework/core/models/result_submission_receipt.gd")
const ActivityStartResult = preload("res://addons/vial_minigame_framework/core/models/activity_start_result.gd")
const ActivityScoreboard = preload("res://addons/vial_minigame_framework/core/models/activity_scoreboard.gd")
const ScoreTotal = preload("res://addons/vial_minigame_framework/core/models/score_total.gd")
const RoundRecap = preload("res://addons/vial_minigame_framework/core/models/round_recap.gd")
const PodiumEntry = preload("res://addons/vial_minigame_framework/core/models/podium_entry.gd")
const PodiumResult = preload("res://addons/vial_minigame_framework/core/models/podium_result.gd")
const IndividualLevelResult = preload("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")

var _active_config: ActivityConfig
var _active_definition: MinigameDefinition
var _active_home_edge := MinigameDefinition.HomeEdge.TOP
var _active_audio_toggle_edge := MinigameDefinition.HomeEdge.RIGHT
var _active_status_hud_edge := MinigameDefinition.StatusHudEdge.BOTTOM
var _active_scoreboard: ActivityScoreboard
var _current_round_scores: ActivityScoreboard
var _last_round_recap: RoundRecap
var _last_podium: PodiumResult
var _individual_result: IndividualLevelResult
var _current_round_index := 0
var _round_completed := false
var _recap_completed := false
var _activity_completed := false
var _activity_cancelled := false
var _home_request_emitted := false
var _reward_progress_reported := false
var _active_player_index := -1

# Read-only state used by the Host while composing and coordinating scenes.
var config: ActivityConfig:
	get:
		return _active_config
var definition: MinigameDefinition:
	get:
		return _active_definition
var round_index: int:
	get:
		return _current_round_index
var home_edge: int:
	get:
		return _active_home_edge
var audio_toggle_edge: int:
	get:
		return _active_audio_toggle_edge
var status_hud_edge: int:
	get:
		return _active_status_hud_edge
var reward_progress_reported: bool:
	get:
		return _reward_progress_reported

func start_activity(activity_config: ActivityConfig) -> ActivityStartResult:
	var validation := validate_config(activity_config)
	if not validation.success:
		return validation
	_active_config = activity_config
	_current_round_index = activity_config.round_index
	_active_scoreboard = _create_initial_scoreboard(activity_config)
	_individual_result = null
	_home_request_emitted = false
	_begin_round()
	return _success("Activity started.")

func _begin_round() -> void:
	_active_definition = _active_config.get_round_definition(_current_round_index)
	_active_home_edge = _active_definition.home_edge
	_active_audio_toggle_edge = _active_definition.audio_toggle_edge
	_active_status_hud_edge = _active_definition.status_hud_edge
	_current_round_scores = _create_initial_scoreboard(_active_config)
	_last_round_recap = null
	_last_podium = null
	_round_completed = false
	_recap_completed = false
	_activity_completed = false
	_activity_cancelled = false
	_home_request_emitted = false
	_reward_progress_reported = false
	_active_player_index = _initial_active_player_index()

func validate_next_round() -> ActivityStartResult:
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
	var next_definition := _active_config.get_round_definition(_current_round_index + 1)
	if next_definition == null or next_definition.scene == null:
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "The next round definition is incomplete.")
	return _success("The next round can begin.")

func advance_to_next_round() -> ActivityStartResult:
	var validation := validate_next_round()
	if not validation.success:
		return validation
	_current_round_index += 1
	_begin_round()
	return _success("Advanced to next round.")

func complete_round_recap() -> ActivityStartResult:
	if _active_config == null or not _round_completed or _last_round_recap == null:
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "The current round has no pending recap.")
	if _recap_completed:
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "The current round recap is already complete.")
	_recap_completed = true
	return _success("Round recap completed.")

func submit_multiplayer_result(result: MultiplayerRoundResult) -> SubmissionReceiptType:
	if _activity_cancelled:
		return SubmissionReceiptType.new(false, SubmissionReceiptType.Code.ROUND_CLOSED, "The activity was cancelled.")
	if _round_completed:
		return SubmissionReceiptType.new(false, SubmissionReceiptType.Code.ALREADY_SUBMITTED, "A result was already accepted for this round.")
	if _activity_completed:
		return SubmissionReceiptType.new(false, SubmissionReceiptType.Code.ROUND_CLOSED, "The round is closed.")
	var validation := _validate_multiplayer_result(result)
	if not validation.accepted:
		return validation
	var previous_accumulated := _active_scoreboard.duplicate_snapshot()
	_apply_result_to_scoreboard(_active_scoreboard, result)
	_apply_result_to_scoreboard(_current_round_scores, result)
	var recap := RoundRecap.new()
	recap.accumulated_before = previous_accumulated
	recap.round_scores = _current_round_scores.duplicate_snapshot()
	recap.accumulated_after = _active_scoreboard.duplicate_snapshot()
	_last_round_recap = recap
	_round_completed = true
	if _current_round_index + 1 >= _active_config.get_round_count():
		_activity_completed = true
		_last_podium = _build_podium()
	return SubmissionReceiptType.new(true, SubmissionReceiptType.Code.ACCEPTED, "The final round result was accepted.")

func submit_individual_result(result: IndividualLevelResult) -> SubmissionReceiptType:
	if _activity_cancelled:
		return SubmissionReceiptType.new(false, SubmissionReceiptType.Code.ROUND_CLOSED, "The activity was cancelled.")
	if not is_individual_activity():
		return SubmissionReceiptType.new(false, SubmissionReceiptType.Code.WRONG_MODE, "A multiplayer round requires final points for every recipient.")
	if result == null:
		return SubmissionReceiptType.new(false, SubmissionReceiptType.Code.INVALID_RESULT, "An individual result cannot be null.")
	if _individual_result != null:
		return SubmissionReceiptType.new(false, SubmissionReceiptType.Code.ALREADY_SUBMITTED, "An individual result was already accepted.")
	_individual_result = result.duplicate_snapshot()
	_activity_completed = true
	return SubmissionReceiptType.new(true, SubmissionReceiptType.Code.ACCEPTED, "The individual result was accepted.")

func set_home_edge(edge: int) -> void:
	_active_home_edge = edge

func set_audio_toggle_edge(edge: int) -> void:
	_active_audio_toggle_edge = edge

func set_status_hud_edge(edge: int) -> void:
	_active_status_hud_edge = edge

func mark_reward_progress_reported() -> void:
	_reward_progress_reported = true

func advance_turn() -> bool:
	if _active_definition == null or not _active_definition.uses_turns or _active_config == null or _active_config.is_individual_mode() or _active_config.player_inputs.is_empty() or _round_completed or _activity_completed or _activity_cancelled:
		return false
	_active_player_index = (_active_player_index + 1) % _active_config.player_inputs.size()
	return true

func get_accumulated_scores() -> ActivityScoreboard:
	if _active_scoreboard == null:
		return null
	return _active_scoreboard.duplicate_snapshot()

func get_individual_result() -> IndividualLevelResult:
	if _individual_result == null:
		return null
	return _individual_result.duplicate_snapshot()

func get_current_round_scores() -> ActivityScoreboard:
	if _current_round_scores == null:
		return null
	return _current_round_scores.duplicate_snapshot()

func get_round_recap() -> RoundRecap:
	if _last_round_recap == null:
		return null
	return _last_round_recap.duplicate_snapshot()

func is_round_complete() -> bool:
	return _round_completed

func is_activity_complete() -> bool:
	return _activity_completed

func is_activity_cancelled() -> bool:
	return _activity_cancelled

func get_active_player_id() -> String:
	if _active_config == null or _active_player_index < 0 or _active_player_index >= _active_config.player_inputs.size():
		return ""
	return _active_config.player_inputs[_active_player_index].player_id

func get_podium() -> PodiumResult:
	if not _activity_completed or _last_podium == null:
		return null
	return _last_podium.duplicate_snapshot()

func get_active_player_ids() -> Array[String]:
	var player_ids: Array[String] = []
	if _active_config == null or _active_config.is_individual_mode():
		return player_ids
	for player in _active_config.player_inputs:
		player_ids.append(player.player_id)
	return player_ids

func get_activity_round_count() -> int:
	return 0 if _active_config == null else _active_config.get_round_count()

func is_individual_activity() -> bool:
	return _active_config != null and _active_config.is_individual_mode()

func get_player_seat(player_id: String) -> int:
	if _active_config == null:
		return ActivityConfig.Seat.INVALID
	return _active_config.get_player_seat(player_id)

func get_player_team(player_id: String) -> int:
	if _active_config == null:
		return ActivityConfig.Team.NONE
	return _active_config.get_player_team(player_id)

func get_score_recipient_id(player_id: String) -> String:
	if _active_config == null:
		return ""
	if not _active_config.team_mode:
		return player_id
	return _active_config.get_team_recipient_id(_active_config.get_player_team(player_id))

func is_team_mode() -> bool:
	return _active_config != null and not _active_config.is_individual_mode() and _active_config.team_mode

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

func get_player_custom_character_texture(player_id: String) -> Texture2D:
	if _active_config == null:
		return null
	for player in _active_config.player_inputs:
		if player.player_id == player_id:
			return player.character_texture
	return null

func get_player_corner_action_texture(player_id: String) -> Texture2D:
	if _active_config == null:
		return null
	for player in _active_config.player_inputs:
		if player.player_id != player_id:
			continue
		var individual_texture: Texture2D = player.corner_action_texture
		if individual_texture != null:
			return individual_texture
		return _active_config.shared_corner_action_texture
	return null

func get_player_corner_action_icon_texture(player_id: String) -> Texture2D:
	if _active_config == null:
		return null
	for player in _active_config.player_inputs:
		if player.player_id != player_id:
			continue
		var individual_texture: Texture2D = player.corner_action_icon_texture
		if individual_texture != null:
			return individual_texture
		return _active_config.shared_corner_action_icon_texture
	return null

func _initial_active_player_index() -> int:
	if _active_config == null or _active_definition == null or not _active_definition.uses_turns or _active_config.is_individual_mode() or _active_config.player_inputs.is_empty():
		return -1
	return 0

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

func _validate_multiplayer_result(result: MultiplayerRoundResult) -> SubmissionReceiptType:
	if _active_config != null and _active_config.is_individual_mode():
		return SubmissionReceiptType.new(false, SubmissionReceiptType.Code.WRONG_MODE, "An individual round requires an approved/not-approved result.")
	if result == null or _active_config == null or _active_scoreboard == null:
		return SubmissionReceiptType.new(false, SubmissionReceiptType.Code.INVALID_RESULT, "A multiplayer result requires an active multiplayer round.")
	var expected_ids := _active_scoreboard.get_recipient_ids()
	if result.entries.size() != expected_ids.size():
		return SubmissionReceiptType.new(false, SubmissionReceiptType.Code.INCOMPLETE_RESULT, "Include one final entry for every score recipient.")
	var seen: Dictionary = {}
	for entry in result.entries:
		if entry == null:
			return SubmissionReceiptType.new(false, SubmissionReceiptType.Code.INVALID_RESULT, "A final score entry cannot be null.")
		if entry.points < 1 or entry.points > 4:
			return SubmissionReceiptType.new(false, SubmissionReceiptType.Code.INVALID_POINTS, "Final points must be between 1 and 4.")
		if _active_scoreboard.get_total(entry.recipient_id) == null:
			return SubmissionReceiptType.new(false, SubmissionReceiptType.Code.UNKNOWN_RECIPIENT, "Unknown score recipient: " + entry.recipient_id)
		if seen.has(entry.recipient_id):
			return SubmissionReceiptType.new(false, SubmissionReceiptType.Code.DUPLICATE_RECIPIENT, "Repeated score recipient: " + entry.recipient_id)
		seen[entry.recipient_id] = true
	return SubmissionReceiptType.new(true, SubmissionReceiptType.Code.ACCEPTED, "The result is valid.")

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

func validate_config(config: ActivityConfig) -> ActivityStartResult:
	if config == null or config.activity_id.strip_edges().is_empty():
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "ActivityConfig requires an activity_id.")
	if config.level <= 0 or config.difficulty.strip_edges().is_empty():
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "ActivityConfig requires a positive level and difficulty.")
	var round_count := config.get_round_count()
	if round_count <= 0 or config.round_index < 0 or config.round_index >= round_count:
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "ActivityConfig requires a valid starting round.")
	if config.is_individual_mode() and round_count != 1:
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "Individual activities require exactly one round.")
	for round_index in round_count:
		var round_definition := config.get_round_definition(round_index)
		if round_definition == null or round_definition.game_id.strip_edges().is_empty() or (round_definition.scene == null and (round_definition.scene_path.is_empty() or not ResourceLoader.exists(round_definition.scene_path, "PackedScene"))):
			return _failure(ActivityStartResult.Code.INVALID_CONFIG, "Every round requires a complete MinigameDefinition.")
		if round_definition.uses_lives and round_definition.starting_lives <= 0:
			return _failure(ActivityStartResult.Code.INVALID_CONFIG, "A round that uses lives requires at least one starting life.")
		if round_definition.uses_timer and round_definition.timer_duration_seconds <= 0.0:
			return _failure(ActivityStartResult.Code.INVALID_CONFIG, "A round that uses a timer requires a positive duration.")
	var player_ids: Dictionary = {}
	var seat_ids: Dictionary = {}
	var team_ids: Dictionary = {}
	for player in config.player_inputs:
		if player == null:
			return _failure(ActivityStartResult.Code.INVALID_ROSTER, "Player inputs cannot be null.")
		var player_id: String = str(player.player_id).strip_edges()
		if player_id.is_empty() or player_ids.has(player_id):
			return _failure(ActivityStartResult.Code.INVALID_ROSTER, "Player IDs must be present and unique.")
		player_ids[player_id] = true
		if not config.is_individual_mode():
			var seat := config.get_player_seat(player_id)
			if seat == ActivityConfig.Seat.INVALID or seat_ids.has(seat):
				return _failure(ActivityStartResult.Code.INVALID_ROSTER, "Multiplayer seats must be valid and unique.")
			seat_ids[seat] = true
	if config.is_individual_mode():
		if config.player_inputs.size() != 1:
			return _failure(ActivityStartResult.Code.INVALID_ROSTER, "Individual activities require exactly one player.")
	else:
		if not config.is_valid_player_count(config.player_inputs.size()):
			return _failure(ActivityStartResult.Code.INVALID_ROSTER, "Multiplayer activities require 2 to 4 players.")
		for player in config.player_inputs:
			if str(player.player_name).strip_edges().is_empty():
				return _failure(ActivityStartResult.Code.INVALID_ROSTER, "Multiplayer players require a name.")
			if config.team_mode:
				var team := config.get_player_team(player.player_id)
				if team not in [ActivityConfig.Team.LEFT, ActivityConfig.Team.RIGHT]:
					return _failure(ActivityStartResult.Code.INVALID_ROSTER, "Team assignments must resolve to a valid column.")
				team_ids[team] = true
		if config.team_mode and team_ids.size() != 2:
			return _failure(ActivityStartResult.Code.INVALID_ROSTER, "Team mode requires players on both columns.")
	return _success("ActivityConfig is valid.")

func cancel_activity() -> ActivityStartResult:
	if _activity_cancelled or _activity_completed:
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "The activity is already terminal.")
	_activity_cancelled = true
	_active_scoreboard = null
	_current_round_scores = null
	_last_round_recap = null
	_last_podium = null
	_individual_result = null
	_round_completed = false
	_recap_completed = false
	_activity_completed = false
	_current_round_index = 0
	return _success("Activity cancelled.")

func request_home() -> ActivityStartResult:
	if _activity_cancelled:
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "The activity is already cancelled.")
	if _activity_completed:
		if _home_request_emitted:
			return _failure(ActivityStartResult.Code.INVALID_CONFIG, "Home was already requested.")
		_home_request_emitted = true
		return _success("Home requested.")
	return cancel_activity()
