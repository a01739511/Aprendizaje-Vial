extends Node
class_name ActivityHost

const ActivityConfig = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const MinigameDefinition = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const RoundContext = preload("res://addons/vial_minigame_framework/core/models/round_context.gd")
const MinigameConnector = preload("res://addons/vial_minigame_framework/connector/minigame_connector.gd")
const MultiplayerRoundResult = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const SubmissionReceiptType = preload("res://addons/vial_minigame_framework/core/models/result_submission_receipt.gd")
const ActivityStartResult = preload("res://addons/vial_minigame_framework/core/models/activity_start_result.gd")
const ActivityScoreboard = preload("res://addons/vial_minigame_framework/core/models/activity_scoreboard.gd")
const RoundRecap = preload("res://addons/vial_minigame_framework/core/models/round_recap.gd")
const PodiumResult = preload("res://addons/vial_minigame_framework/core/models/podium_result.gd")
const IndividualLevelResult = preload("res://addons/vial_minigame_framework/core/models/individual_level_result.gd")
const RewardAssignment = preload("res://addons/vial_minigame_framework/core/models/reward_assignment.gd")
const RoundResourcesType = preload("res://addons/vial_minigame_framework/core/runtime/round_resources.gd")
const PodiumView = preload("res://addons/vial_minigame_framework/ui/podium_view.gd")
const PODIUM_VIEW_SCENE = preload("res://addons/vial_minigame_framework/ui/podium_view.tscn")
const RoundRecapViewType = preload("res://addons/vial_minigame_framework/ui/round_recap_view.gd")
const ROUND_RECAP_VIEW_SCENE = preload("res://addons/vial_minigame_framework/ui/round_recap_view.tscn")
const IndividualResultView = preload("res://addons/vial_minigame_framework/ui/individual_result_view.gd")
const INDIVIDUAL_RESULT_VIEW_SCENE = preload("res://addons/vial_minigame_framework/ui/individual_result_view.tscn")
const HOME_HOLD_CONTROL_SCENE = preload("res://addons/vial_minigame_framework/ui/home_hold_control.tscn")
const DevelopmentPrincipleNotificationType = preload("res://addons/vial_minigame_framework/ui/development_principle_notification.gd")

const ActivitySessionType = preload("res://addons/vial_minigame_framework/core/runtime/activity_session.gd")

const CONNECTOR_GROUP := "vial_minigame_connector"
const EDGE_REPOSITION_DURATION_SCALE := 1.5

signal multiplayer_round_result_received(result: MultiplayerRoundResult)
signal round_completed(result: MultiplayerRoundResult)
signal active_connector_changed(connector: MinigameConnector)
signal activity_completed(final_scores: ActivityScoreboard)
signal individual_result_received(result: IndividualLevelResult)
signal individual_level_completed(result: IndividualLevelResult)
signal turn_requested
signal active_player_changed(player_id: String)
signal activity_cancelled
signal home_requested
signal reward_points_assigned(assignment: RewardAssignment)
signal round_recap_presented(view: RoundRecapViewType)
signal lives_changed(remaining: int, maximum: int)
signal lives_depleted
signal timer_changed(remaining_seconds: float, duration_seconds: float)
signal timer_expired
signal development_notification_shown(message: String)
signal scene_load_failed(message: String)

var _session := ActivitySessionType.new()
var _active_scene: Node
var _active_connector: MinigameConnector
var _home_hold_control: Control
var _shared_shell: Control
var _round_resources: RoundResourcesType
var _active_development_notification: Control
var _pending_development_notification := ""
var _pending_development_notification_duration := DevelopmentPrincipleNotificationType.DEFAULT_DURATION_SECONDS
var _round_recap_view: RoundRecapViewType
var _round_recap_advancing := false

## Instantiates the configured minigame scene and discovers its one connector.
## The scene root remains free to be Node2D, Control, or another game node.
func start_activity(config: ActivityConfig) -> ActivityStartResult:
	var validation_result := _session.validate_config(config)
	if not validation_result.success:
		return validation_result
	var definition := config.get_round_definition(config.round_index)
	var instance = definition.scene.instantiate()
	var connector = _find_connector(instance)
	if connector == null:
		instance.free()
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "The minigame scene has no unique connector.")
	_close_round_connection()
	add_child(instance)
	_session.start_activity(config)
	_active_scene = instance
	_active_connector = connector
	_round_recap_advancing = false
	_configure_round_resources(definition)
	_bind_active_connector(_active_connector)
	active_connector_changed.emit(_active_connector)
	get_home_hold_control()
	call_deferred("_deliver_round_context", _active_connector)
	return _success("Activity started.")

## Public access to the active scene's connector.
func get_active_connector() -> MinigameConnector:
	return _active_connector

## Returns the home-button edge configured by the active minigame.
func get_home_edge() -> int:
	match _session.home_edge:
		MinigameDefinition.HomeEdge.TOP, MinigameDefinition.HomeEdge.RIGHT, MinigameDefinition.HomeEdge.BOTTOM, MinigameDefinition.HomeEdge.LEFT:
			return _session.home_edge
	return MinigameDefinition.HomeEdge.TOP

## Returns the edge selected for the shared speaker mute control.
func get_audio_toggle_edge() -> int:
	match _session.audio_toggle_edge:
		MinigameDefinition.HomeEdge.TOP, MinigameDefinition.HomeEdge.RIGHT, MinigameDefinition.HomeEdge.BOTTOM, MinigameDefinition.HomeEdge.LEFT:
			return _session.audio_toggle_edge
	return MinigameDefinition.HomeEdge.RIGHT

## Returns the edge selected for the shared lives/timer HUD.
func get_status_hud_edge() -> int:
	match _session.status_hud_edge:
		MinigameDefinition.StatusHudEdge.TOP, MinigameDefinition.StatusHudEdge.BOTTOM:
			return _session.status_hud_edge
	return MinigameDefinition.StatusHudEdge.BOTTOM

func is_shared_component_available(component: int) -> bool:
	return _session.definition != null and _session.definition.is_shared_component_available(component)

func is_shared_component_selected(component: int) -> bool:
	if _session.definition == null or not _session.definition.is_shared_component_selected(component):
		return false
	if is_individual_activity() and component != MinigameDefinition.SharedComponent.STATUS_HUD:
		return false
	return true

func is_shared_component_enabled(component: int) -> bool:
	## Compatibility alias for integrations from alpha versions.
	return is_shared_component_selected(component)

func is_shared_component_initially_visible(component: int) -> bool:
	return is_shared_component_selected(component) and _session.definition.is_shared_component_initially_visible(component)

func get_shared_component_transition_duration() -> float:
	return 0.3 if _session.definition == null else _session.definition.shared_component_transition_duration_seconds

## Returns the one persistent home hold control owned by the Host.
func get_home_hold_control() -> Control:
	if is_instance_valid(_home_hold_control):
		return _home_hold_control
	_home_hold_control = HOME_HOLD_CONTROL_SCENE.instantiate() as Control
	if _home_hold_control == null:
		return null
	add_child(_home_hold_control)
	_home_hold_control.call("bind_to_host", self)
	return _home_hold_control

## Returns the shared speaker control created by the presentation shell.
func get_audio_toggle_control() -> Control:
	if is_instance_valid(_shared_shell) and _shared_shell.has_method("get_audio_toggle_control"):
		return _shared_shell.call("get_audio_toggle_control") as Control
	return null

## Registers the one shared visual shell owned by the consuming project.
func set_shared_shell(shell: Control) -> void:
	if is_instance_valid(_shared_shell) and _shared_shell.has_signal("corner_button_pressed"):
		var previous_corner_callback := _on_shared_corner_button_pressed.bind(_shared_shell)
		if _shared_shell.is_connected("corner_button_pressed", previous_corner_callback):
			_shared_shell.disconnect("corner_button_pressed", previous_corner_callback)
	if is_instance_valid(_shared_shell) and _shared_shell.has_signal("game_region_changed"):
		var previous_region_callback := Callable(self, "_on_shared_game_region_changed")
		if _shared_shell.is_connected("game_region_changed", previous_region_callback):
			_shared_shell.disconnect("game_region_changed", previous_region_callback)
	_shared_shell = shell
	if is_instance_valid(_shared_shell) and _shared_shell.has_signal("corner_button_pressed"):
		_shared_shell.connect("corner_button_pressed", _on_shared_corner_button_pressed.bind(_shared_shell))
	if is_instance_valid(_shared_shell) and _shared_shell.has_signal("game_region_changed"):
		_shared_shell.connect("game_region_changed", Callable(self, "_on_shared_game_region_changed"))
		if _active_connector != null and _shared_shell.has_method("get_game_region_rect"):
			_active_connector._publish_game_region(_shared_shell.call("get_game_region_rect"))
	_show_pending_development_notification()

func get_shared_shell() -> Control:
	return _shared_shell

## Returns the activity-owned accumulated totals, initialized at zero.
func get_accumulated_scores() -> ActivityScoreboard:
	return _session.get_accumulated_scores()

## Returns the accepted individual level result, if this is an individual activity.
func get_individual_result() -> IndividualLevelResult:
	return _session.get_individual_result()

## Creates the shared individual result popup after terminal acceptance.
func create_individual_result_view() -> IndividualResultView:
	var result := _session.get_individual_result()
	if _session.config == null or not _session.config.is_individual_mode() or result == null:
		return null
	var view := INDIVIDUAL_RESULT_VIEW_SCENE.instantiate() as IndividualResultView
	view.render(result)
	view.bind_to_host(self)
	return view

## Returns the Host-owned life pool and round timer for the active round.
func get_round_resources() -> RoundResourcesType:
	return _ensure_round_resources()

## Shows a small, non-interactive notification over the minigame.
func show_development_notification(
		message: String,
		duration_seconds: float = DevelopmentPrincipleNotificationType.DEFAULT_DURATION_SECONDS
) -> bool:
	if not _can_change_round_layout() or not _session.definition.uses_development_notifications or message.strip_edges().is_empty() or not is_finite(duration_seconds) or duration_seconds <= 0.0:
		return false
	_pending_development_notification = message.strip_edges()
	_pending_development_notification_duration = maxf(duration_seconds, 0.1)
	_show_pending_development_notification()
	return true

## Returns the current round's local scores, separate from the cup total.
func get_current_round_scores() -> ActivityScoreboard:
	return _session.get_current_round_scores()

## Returns the completed round's previous, local, and new score snapshots.
func get_round_recap() -> RoundRecap:
	return _session.get_round_recap()

## Returns the visible shared recap while the next round is waiting to begin.
func get_round_recap_view() -> RoundRecapViewType:
	if not is_instance_valid(_round_recap_view):
		return null
	return _round_recap_view

## Returns whether the active round has accepted its complete result.
func is_round_complete() -> bool:
	return _session.is_round_complete()

## Returns whether every configured round has completed.
func is_activity_complete() -> bool:
	return _session.is_activity_complete()

## Returns whether the Host cancellation boundary has been triggered.
func is_activity_cancelled() -> bool:
	return _session.is_activity_cancelled()

## Requests the external flow to leave a completed activity, preserving its result.
## While active, the same home action cancels and discards the activity.
func request_home() -> ActivityStartResult:
	if _session.is_activity_cancelled():
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "The activity is already cancelled.")
	if _session.is_activity_complete():
		if _session.is_individual_activity():
			return _failure(ActivityStartResult.Code.INVALID_CONFIG, "Use the individual result action to leave this activity.")
		var result := _session.request_home()
		if result.success:
			home_requested.emit()
		return result
	return cancel_activity()

## Leaves a completed individual level only after the result popup action is pressed.
func request_individual_result_home() -> ActivityStartResult:
	if not _session.is_individual_activity() or not _session.is_activity_complete():
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "There is no completed individual result to leave.")
	var result := _session.request_home()
	if result.success:
		home_requested.emit()
	return result

## Marks the activity cancelled and discards its score and progression state.
func cancel_activity() -> ActivityStartResult:
	var result := _session.cancel_activity()
	if not result.success:
		return result
	_close_round_connection()
	_dismiss_round_recap_view()
	if _round_resources != null:
		_round_resources.finish_round()
	if is_instance_valid(_active_development_notification):
		_active_development_notification.queue_free()
	activity_cancelled.emit()
	return result

## Returns the Host-selected active player, or empty when turns are disabled.
func get_active_player_id() -> String:
	return _session.get_active_player_id()

## Returns the ordered podium only after the multiplayer cup is complete.
func get_podium() -> PodiumResult:
	return _session.get_podium()

## Creates the shared Godot podium component from the completed podium model.
func create_podium_view() -> PodiumView:
	var podium := _session.get_podium()
	if podium == null:
		return null
	var view := PODIUM_VIEW_SCENE.instantiate() as PodiumView
	view.render(podium)
	view.bind_to_host(self)
	return view

## Closes the current round recap so the Host may load the next round.
func complete_round_recap() -> ActivityStartResult:
	var result := _session.complete_round_recap()
	if result.success:
		_dismiss_round_recap_view()
	return result

func advance_to_next_round() -> ActivityStartResult:
	var validation := _session.validate_next_round()
	if not validation.success:
		return validation
	var next_definition := _session.config.get_round_definition(_session.round_index + 1)
	var next_scene = next_definition.scene.instantiate()
	var next_connector = _find_connector(next_scene)
	if next_connector == null:
		next_scene.free()
		return _failure(ActivityStartResult.Code.INVALID_CONFIG, "The next round scene has no unique connector.")
	_close_round_connection()
	if is_instance_valid(_active_scene):
		_active_scene.free()
	var result := _session.advance_to_next_round()
	_active_scene = next_scene
	_active_connector = next_connector
	_configure_round_resources(next_definition)
	add_child(_active_scene)
	_bind_active_connector(_active_connector)
	if _shared_shell != null and _shared_shell.has_method("bind_to_host"):
		_shared_shell.bind_to_host(self)
	active_connector_changed.emit(_active_connector)
	call_deferred("_deliver_round_context", _active_connector)
	return result

## Composes the shared visible label from roster name and stable player number.
func get_active_player_ids() -> Array[String]:
	return _session.get_active_player_ids()

## Returns the number of configured rounds in the current activity.
func get_activity_round_count() -> int:
	return _session.get_activity_round_count()

## Returns whether the active activity uses the individual shell mode.
func is_individual_activity() -> bool:
	return _session.is_individual_activity()

## Returns the stable seat assigned to a present multiplayer player.
func get_player_seat(player_id: String) -> int:
	return _session.get_player_seat(player_id)

## Returns the shared column team for a present multiplayer player.
func get_player_team(player_id: String) -> int:
	return _session.get_player_team(player_id)

## Returns the recipient ID used by the shared scoreboard for a player.
func get_score_recipient_id(player_id: String) -> String:
	return _session.get_score_recipient_id(player_id)

func is_team_mode() -> bool:
	return _session.is_team_mode()

func get_seat_rotation(seat: int) -> float:
	return _session.get_seat_rotation(seat)

func get_seat_inward_direction(seat: int) -> Vector2:
	return _session.get_seat_inward_direction(seat)

## Validates and applies a minigame request to move the shared Home control.
func _on_home_edge_change_requested(edge: int) -> void:
	if not _can_change_round_layout() or edge not in [
		MinigameDefinition.HomeEdge.TOP,
		MinigameDefinition.HomeEdge.RIGHT,
		MinigameDefinition.HomeEdge.BOTTOM,
		MinigameDefinition.HomeEdge.LEFT,
	]:
		return
	var previous_home_edge := _session.home_edge
	if previous_home_edge == edge:
		return
	_session.set_home_edge(edge)
	if _active_connector.get_round_context() != null:
		_active_connector._publish_home_edge(edge)
	var status_moves_with_home := (
		_status_hud_shares_home_edge(_session.status_hud_edge, previous_home_edge)
		or _status_hud_shares_home_edge(_session.status_hud_edge, edge)
	)
	var audio_moves_with_home := (
		_session.audio_toggle_edge == previous_home_edge
		or _session.audio_toggle_edge == edge
		or (
			_status_hud_shares_home_edge(_session.status_hud_edge, _session.audio_toggle_edge)
			and status_moves_with_home
		)
	)
	_animate_shared_edge_layout(
		true,
		status_moves_with_home,
		audio_moves_with_home,
		false,
		status_moves_with_home,
		audio_moves_with_home
	)

## Validates and applies a minigame request to move the shared speaker control.
func _on_audio_toggle_edge_change_requested(edge: int) -> void:
	if not _can_change_round_layout() or edge not in [
		MinigameDefinition.HomeEdge.TOP,
		MinigameDefinition.HomeEdge.RIGHT,
		MinigameDefinition.HomeEdge.BOTTOM,
		MinigameDefinition.HomeEdge.LEFT,
	]:
		return
	var previous_edge := _session.audio_toggle_edge
	if previous_edge == edge:
		return
	_session.set_audio_toggle_edge(edge)
	if _active_connector.get_round_context() != null:
		_active_connector._publish_audio_toggle_edge(edge)
	var home_moves_with_audio := _session.home_edge == previous_edge or _session.home_edge == edge
	var status_moves_with_audio := (
		_status_hud_shares_home_edge(_session.status_hud_edge, previous_edge)
		or _status_hud_shares_home_edge(_session.status_hud_edge, edge)
	)
	_animate_shared_edge_layout(
		home_moves_with_audio,
		status_moves_with_audio,
		true,
		home_moves_with_audio,
		status_moves_with_audio,
		true
	)

## Validates and applies a minigame request to move the shared lives/timer HUD.
func _on_status_hud_edge_change_requested(edge: int) -> void:
	if not _can_change_round_layout() or not is_shared_component_selected(MinigameDefinition.SharedComponent.STATUS_HUD) or edge not in [
		MinigameDefinition.StatusHudEdge.TOP,
		MinigameDefinition.StatusHudEdge.BOTTOM,
	]:
		return
	var previous_status_edge := _session.status_hud_edge
	if previous_status_edge == edge:
		return
	_session.set_status_hud_edge(edge)
	if _active_connector.get_round_context() != null:
		_active_connector._publish_status_hud_edge(edge)
	var home_moves_with_status := (
		_status_hud_shares_home_edge(previous_status_edge, _session.home_edge)
		or _status_hud_shares_home_edge(edge, _session.home_edge)
	)
	var audio_moves_with_status := (
		_status_hud_shares_home_edge(previous_status_edge, _session.audio_toggle_edge)
		or _status_hud_shares_home_edge(edge, _session.audio_toggle_edge)
	)
	_animate_shared_edge_layout(
		home_moves_with_status,
		true,
		audio_moves_with_status,
		home_moves_with_status,
		false,
		audio_moves_with_status
	)

func _status_hud_shares_home_edge(status_edge: int, home_edge: int) -> bool:
	return (
		status_edge == MinigameDefinition.StatusHudEdge.TOP
		and home_edge == MinigameDefinition.HomeEdge.TOP
	) or (
		status_edge == MinigameDefinition.StatusHudEdge.BOTTOM
		and home_edge == MinigameDefinition.HomeEdge.BOTTOM
	)

func _can_change_round_layout() -> bool:
	return (
		_active_connector != null
		and _session.definition != null
		and _round_resources != null
		and _round_resources.is_round_active()
		and not _session.is_round_complete()
		and not _session.is_activity_complete()
		and not _session.is_activity_cancelled()
	)

func _animate_shared_edge_layout(
		fade_home: bool,
		fade_status_hud: bool,
		fade_audio_toggle: bool,
		move_home: bool,
		move_status_hud: bool,
		move_audio_toggle: bool
) -> void:
	if is_instance_valid(_shared_shell) and _shared_shell.has_method("animate_edge_reposition"):
		_shared_shell.call(
			"animate_edge_reposition",
			get_shared_component_transition_duration() * EDGE_REPOSITION_DURATION_SCALE,
			fade_home,
			fade_status_hud,
			fade_audio_toggle,
			move_home,
			move_status_hud,
			move_audio_toggle
		)
	elif is_instance_valid(_shared_shell) and _shared_shell.has_method("refresh_layout"):
		_shared_shell.call("refresh_layout", _shared_shell.size)

func _on_shared_game_region_changed(region: Rect2) -> void:
	if _active_connector != null:
		_active_connector._publish_game_region(region)

func _on_shared_corner_button_pressed(seat: int, player_id: String, source: Control) -> void:
	if source != _shared_shell or not _can_change_round_layout() or not is_shared_component_selected(MinigameDefinition.SharedComponent.CORNER_ACTIONS) or _session.get_player_seat(player_id) != seat:
		return
	_active_connector._publish_corner_action(player_id)

func get_player_display_name(player_id: String) -> String:
	return _session.get_player_display_name(player_id)

## Resolves a player's own texture, falling back to the activity texture.
func get_player_character_texture(player_id: String) -> Texture2D:
	return _session.get_player_character_texture(player_id)

## Returns only a texture explicitly assigned to this player, without applying
## the shared activity fallback.
func get_player_custom_character_texture(player_id: String) -> Texture2D:
	return _session.get_player_custom_character_texture(player_id)

## Resolves a player's corner-button texture, falling back to the activity image.
func get_player_corner_action_texture(player_id: String) -> Texture2D:
	return _session.get_player_corner_action_texture(player_id)

## Resolves a player's corner-button icon, falling back to the activity icon.
func get_player_corner_action_icon_texture(player_id: String) -> Texture2D:
	return _session.get_player_corner_action_icon_texture(player_id)

## Emits a visual reward assignment without changing the authoritative score.
## The completed round result remains the only score submission boundary.
func _apply_reward_notification(player_id: String, points: int = 1) -> bool:
	if _session.config == null or _session.config.is_individual_mode() or points <= 0:
		return false
	if (
		_session.is_activity_cancelled()
		or _session.is_activity_complete()
		or _session.is_round_complete()
		or _round_resources == null
		or not _round_resources.is_round_active()
	):
		return false
	if _session.config.get_player_seat(player_id) == ActivityConfig.Seat.INVALID:
		return false
	if _session.definition != null and _session.definition.uses_turns and player_id != get_active_player_id():
		return false
	_session.mark_reward_progress_reported()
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

func _deliver_round_context(connector: MinigameConnector) -> void:
	if not is_instance_valid(connector) or connector != _active_connector or not _can_change_round_layout():
		return
	var context := RoundContext.new()
	context.activity_id = _session.config.activity_id
	context.game_id = _session.definition.game_id
	context.game_display_name = _session.definition.display_name if not _session.definition.display_name.is_empty() else _session.definition.game_id
	context.round_index = _session.round_index
	context.total_rounds = _session.config.get_round_count()
	context.uses_turns = _session.definition.uses_turns and not _session.is_individual_activity()
	context.home_edge = get_home_edge()
	context.audio_toggle_edge = get_audio_toggle_edge()
	context.status_hud_edge = get_status_hud_edge()
	if is_instance_valid(_shared_shell) and _shared_shell.has_method("get_game_region_rect"):
		context.game_region_rect = _shared_shell.call("get_game_region_rect")
	context.available_shared_components = MinigameDefinition.ALL_SHARED_COMPONENTS
	context.selected_shared_components = 0
	for component in [
		MinigameDefinition.SharedComponent.PLAYER_CARDS,
		MinigameDefinition.SharedComponent.CORNER_ACTIONS,
		MinigameDefinition.SharedComponent.REWARD_CHARACTERS,
		MinigameDefinition.SharedComponent.STATUS_HUD,
	]:
		if is_shared_component_selected(component):
			context.selected_shared_components = context.selected_shared_components | component
	context.initially_hidden_shared_components = _session.definition.initially_hidden_shared_components & context.selected_shared_components
	context.shared_component_transition_duration_seconds = _session.definition.shared_component_transition_duration_seconds
	context.uses_development_notifications = _session.definition.uses_development_notifications
	context.development_notification_edge = _session.definition.development_notification_edge
	context.uses_lives = _session.definition.uses_lives
	context.starting_lives = _session.definition.starting_lives if _session.definition.uses_lives else 0
	context.uses_timer = _session.definition.uses_timer
	context.timer_duration_seconds = _session.definition.timer_duration_seconds if _session.definition.uses_timer else 0.0
	context.development_principle = _session.definition.development_principle
	context.active_player_id = get_active_player_id()
	context.level = _session.config.level
	context.difficulty = _session.config.difficulty
	context.activity_seed = _session.config.activity_seed
	context.place_id = _session.config.place_id
	context.individual_mode = _session.config.is_individual_mode()
	context.team_mode = _session.is_team_mode()
	context.active_player_ids = get_active_player_ids()
	for player_id in context.active_player_ids:
		context.player_display_names[player_id] = get_player_display_name(player_id)
		context.player_seats[player_id] = get_player_seat(player_id)
	var scores := _session.get_accumulated_scores()
	if scores != null:
		context.score_recipient_ids = scores.get_recipient_ids()
		for player_id in context.active_player_ids:
			context.player_score_recipients[player_id] = get_score_recipient_id(player_id)
	connector._begin_round(context)
	if connector != _active_connector or not _can_change_round_layout():
		return
	if not _session.definition.development_principle.strip_edges().is_empty():
		show_development_notification(_session.definition.development_principle)

func _on_next_turn_requested() -> void:
	if _round_resources == null or not _round_resources.is_round_active() or not _session.advance_turn():
		return
	var active_player_id := get_active_player_id()
	_active_connector._publish_active_player(active_player_id)
	active_player_changed.emit(active_player_id)
	turn_requested.emit()

func _on_reward_notification_requested(player_id: String, points: int) -> void:
	_apply_reward_notification(player_id, points)

func _on_development_notification_requested(message: String, duration_seconds: float) -> void:
	show_development_notification(message, duration_seconds)

func _submit_multiplayer_result(result: MultiplayerRoundResult, source: MinigameConnector) -> SubmissionReceiptType:
	if source != _active_connector:
		return SubmissionReceiptType.new(false, SubmissionReceiptType.Code.STALE_ROUND, "The connector belongs to a previous round.")
	var receipt := _session.submit_multiplayer_result(result)
	if not receipt.accepted:
		return receipt
	_close_round_connection()
	if _round_resources != null:
		_round_resources.finish_round()
	# Team results cannot identify the player who scored during a turn.
	# Turn-based minigames request that effect at the scoring moment instead.
	if not _session.reward_progress_reported and not _session.definition.uses_turns:
		_emit_reward_assignments(result)
	_finish_multiplayer_round(result)
	return receipt

func _finish_multiplayer_round(result: MultiplayerRoundResult) -> void:
	await _transition_shared_shell("transition_out_of_minigame")
	multiplayer_round_result_received.emit(result)
	round_completed.emit(result)
	if _session.is_activity_complete():
		activity_completed.emit(_session.get_accumulated_scores())
		await get_tree().process_frame
		await _transition_shared_shell("reveal_result_screen")
	else:
		_present_round_recap()
		await get_tree().process_frame
		await _transition_shared_shell("reveal_result_screen")
		if is_instance_valid(_round_recap_view):
			round_recap_presented.emit(_round_recap_view)

func _present_round_recap() -> void:
	var recap := _session.get_round_recap()
	if _session.config == null or recap == null or _session.round_index + 1 >= _session.config.get_round_count():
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
	for recipient_id in recap.accumulated_after.get_recipient_ids():
		recipient_names[recipient_id] = _get_recipient_display_name(recipient_id)
	view.render(
		recap,
		recipient_names,
		_session.round_index + 1,
		_session.config.get_round_count(),
		_session.definition.display_name if not _session.definition.display_name.is_empty() else _session.definition.game_id
	)
	view.bind_to_host(self)
	_round_recap_view = view
	_round_recap_advancing = false
	view.sequence_completed.connect(_on_round_recap_sequence_completed, CONNECT_ONE_SHOT)
	visual_parent.add_child(view)

func _get_recipient_display_name(recipient_id: String) -> String:
	if _session.config == null:
		return recipient_id
	if _session.config.team_mode:
		if recipient_id == ActivityConfig.TEAM_RECIPIENT_LEFT_ID:
			return "Equipo izquierdo"
		if recipient_id == ActivityConfig.TEAM_RECIPIENT_RIGHT_ID:
			return "Equipo derecho"
		return recipient_id
	var player_name := get_player_display_name(recipient_id)
	return recipient_id if player_name.is_empty() else player_name

func _on_round_recap_sequence_completed() -> void:
	if _round_recap_advancing or _session.is_activity_cancelled() or _session.is_activity_complete():
		return
	_round_recap_advancing = true
	await _transition_shared_shell("cover_result_screen_transition")
	if _session.is_activity_cancelled():
		_round_recap_advancing = false
		return
	if not await _prepare_next_round_scene():
		_round_recap_advancing = false
		return
	if _session.is_activity_cancelled():
		_round_recap_advancing = false
		return
	var recap_result := complete_round_recap()
	if not recap_result.success:
		_round_recap_advancing = false
		return
	var advance_result := advance_to_next_round()
	if not advance_result.success:
		_round_recap_advancing = false
		return
	await get_tree().process_frame
	await _transition_shared_shell("reveal_gameplay_transition")
	_round_recap_advancing = false

## Load only the upcoming round after its predecessor has finished.
func _prepare_next_round_scene() -> bool:
	var next_definition := _session.config.get_round_definition(_session.round_index + 1)
	if next_definition == null:
		scene_load_failed.emit("The next round is missing")
		return false
	if next_definition.scene != null:
		return true
	_close_round_connection()
	if is_instance_valid(_active_scene):
		_active_scene.free()
	_active_scene = null
	_active_connector = null
	if _session.definition != null and not _session.definition.scene_path.is_empty():
		_session.definition.scene = null
	var path := next_definition.scene_path
	if path.is_empty() or ResourceLoader.load_threaded_request(path, "PackedScene", false) != OK:
		scene_load_failed.emit("Could not request the next minigame")
		return false
	while true:
		var status := ResourceLoader.load_threaded_get_status(path)
		if status == ResourceLoader.THREAD_LOAD_LOADED:
			var loaded_scene := ResourceLoader.load_threaded_get(path) as PackedScene
			if _session.is_activity_cancelled():
				return false
			if loaded_scene == null:
				scene_load_failed.emit("Could not load the next minigame")
				return false
			next_definition.scene = loaded_scene
			return true
		if status == ResourceLoader.THREAD_LOAD_FAILED or status == ResourceLoader.THREAD_LOAD_INVALID_RESOURCE:
			scene_load_failed.emit("Could not load the next minigame")
			return false
		await get_tree().process_frame
	return false

func _transition_shared_shell(method_name: String) -> void:
	if not is_instance_valid(_shared_shell) or not _shared_shell.has_method(method_name):
		return
	await _shared_shell.call(method_name)

func _dismiss_round_recap_view() -> void:
	if is_instance_valid(_round_recap_view):
		_round_recap_view.queue_free()
	_round_recap_view = null

func _emit_reward_assignments(result: MultiplayerRoundResult) -> void:
	if _session.config == null or _session.config.is_individual_mode():
		return
	if _session.config.team_mode:
		for entry in result.entries:
			if entry.points <= 0:
				continue
			for player in _session.config.player_inputs:
				var team_id := _session.config.get_team_recipient_id(_session.config.get_player_team(player.player_id))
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

func _submit_individual_result(result: IndividualLevelResult, source: MinigameConnector) -> SubmissionReceiptType:
	if source != _active_connector:
		return SubmissionReceiptType.new(false, SubmissionReceiptType.Code.STALE_ROUND, "The connector belongs to a previous round.")
	var receipt := _session.submit_individual_result(result)
	if not receipt.accepted:
		return receipt
	if is_instance_valid(_active_scene):
		_active_scene.process_mode = Node.PROCESS_MODE_DISABLED
	_close_round_connection()
	if _round_resources != null:
		_round_resources.finish_round()
	_finish_individual_round()
	return receipt

func _finish_individual_round() -> void:
	if is_instance_valid(_shared_shell) and _shared_shell.has_method("transition_to_individual_result"):
		_shared_shell.call("transition_to_individual_result")
	individual_result_received.emit(_session.get_individual_result())
	individual_level_completed.emit(_session.get_individual_result())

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

func _ensure_round_resources() -> RoundResourcesType:
	if is_instance_valid(_round_resources):
		return _round_resources
	_round_resources = RoundResourcesType.new()
	add_child(_round_resources)
	_round_resources.lives_changed.connect(_on_lives_changed)
	_round_resources.lives_depleted.connect(_on_lives_depleted)
	_round_resources.timer_changed.connect(_on_timer_changed)
	_round_resources.timer_expired.connect(_on_timer_expired)
	return _round_resources

func _configure_round_resources(definition: MinigameDefinition) -> void:
	var resources := _ensure_round_resources()
	resources.configure(
		definition.uses_lives,
		definition.starting_lives,
		definition.uses_timer,
		definition.timer_duration_seconds
	)
	if is_instance_valid(_shared_shell) and _shared_shell.has_method("refresh_activity_status"):
		_shared_shell.call("refresh_activity_status")

func _bind_active_connector(connector: MinigameConnector) -> void:
	connector._bind_multiplayer_result_receiver(_submit_multiplayer_result.bind(connector))
	connector._bind_individual_result_receiver(_submit_individual_result.bind(connector))
	connector.reward_notification_requested.connect(_on_reward_notification_requested)
	connector.next_turn_requested.connect(_on_next_turn_requested)
	connector.development_notification_requested.connect(_on_development_notification_requested)
	connector.shared_component_visibility_requested.connect(_on_shared_component_visibility_requested)
	connector.home_edge_change_requested.connect(_on_home_edge_change_requested)
	connector.audio_toggle_edge_change_requested.connect(_on_audio_toggle_edge_change_requested)
	connector.status_hud_edge_change_requested.connect(_on_status_hud_edge_change_requested)
	connector._bind_round_resources(_ensure_round_resources())

func _close_round_connection() -> void:
	if is_instance_valid(_active_connector):
		_active_connector._end_round()
	_pending_development_notification = ""

func _on_shared_component_visibility_requested(component: int, visible: bool) -> void:
	if not _can_change_round_layout() or not is_shared_component_selected(component):
		return
	if is_instance_valid(_shared_shell) and _shared_shell.has_method("set_shared_component_visible"):
		_shared_shell.call("set_shared_component_visible", component, visible, get_shared_component_transition_duration())

func _show_pending_development_notification() -> void:
	if _pending_development_notification.is_empty() or not is_instance_valid(_shared_shell) or not _can_change_round_layout() or not _session.definition.uses_development_notifications:
		return
	if is_instance_valid(_active_development_notification):
		_active_development_notification.queue_free()
	var notification := DevelopmentPrincipleNotificationType.new()
	_shared_shell.add_child(notification)
	_active_development_notification = notification
	var safe_rect := Rect2(Vector2.ZERO, _shared_shell.size)
	if _shared_shell.has_method("get_safe_rect"):
		safe_rect = _shared_shell.call("get_safe_rect")
	var notification_width := maxf(minf(360.0, safe_rect.size.x - 32.0), 180.0)
	notification.show_notification(
		_pending_development_notification,
		_pending_development_notification_duration,
		notification_width,
		_session.definition.development_notification_edge
	)
	development_notification_shown.emit(_pending_development_notification)
	_pending_development_notification = ""

func _on_lives_changed(remaining: int, maximum: int) -> void:
	lives_changed.emit(remaining, maximum)

func _on_lives_depleted() -> void:
	lives_depleted.emit()

func _on_timer_changed(remaining_seconds: float, duration_seconds: float) -> void:
	timer_changed.emit(remaining_seconds, duration_seconds)

func _on_timer_expired() -> void:
	timer_expired.emit()
