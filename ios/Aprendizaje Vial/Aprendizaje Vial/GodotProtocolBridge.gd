extends Node

signal start_game(payload: Dictionary)
signal cancel_game(session_id: String)
signal audio_enabled_changed(enabled: bool)

const SINGLETON_NAME := "AprendizajeVialProtocol"
const CONTRACT_VERSION := 1
const REQUEST_PATH := "user://aprendizaje_vial_request.json"
const RESULT_PATH := "user://aprendizaje_vial_result.json"
const READY_PATH := "user://aprendizaje_vial_ready.json"
const GAMEPLAY_READY_PATH := "user://aprendizaje_vial_gameplay_ready.json"
const AUDIO_STATE_PATH := "user://aprendizaje_vial_audio_state.json"
const AUDIO_REQUEST_PATH := "user://aprendizaje_vial_audio_request.json"

var _poll_timer: Timer
var _did_report_ready := false
var _active_session_id := ""
var _frame_reported := false
var _audio_enabled := true
var _audio_state_timestamp := 0.0


func _enter_tree() -> void:
	if not Engine.has_singleton(SINGLETON_NAME):
		Engine.register_singleton(SINGLETON_NAME, self)


func _ready() -> void:
	RenderingServer.frame_post_draw.connect(_on_frame_post_draw)
	_poll_timer = Timer.new()
	_poll_timer.wait_time = 0.08
	_poll_timer.timeout.connect(_poll_request)
	add_child(_poll_timer)
	_poll_timer.start()


func _exit_tree() -> void:
	if RenderingServer.frame_post_draw.is_connected(_on_frame_post_draw):
		RenderingServer.frame_post_draw.disconnect(_on_frame_post_draw)
	if Engine.has_singleton(SINGLETON_NAME) and Engine.get_singleton(SINGLETON_NAME) == self:
		Engine.unregister_singleton(SINGLETON_NAME)


func hostReady() -> void:
	if _did_report_ready:
		return
	_did_report_ready = true
	_write_json(READY_PATH, {
		"protocol_version": CONTRACT_VERSION,
		"ready": true
	})


func _on_frame_post_draw() -> void:
	if _frame_reported or _active_session_id.is_empty():
		return
	# The autoload connects before GameHost, which clears this marker in its own
	# frame_post_draw callback. It is set only after the selected scene is mounted.
	var host := get_tree().current_scene
	if host == null or str(host.get("_pending_ready_session")) != _active_session_id:
		return
	_frame_reported = true
	_write_json(GAMEPLAY_READY_PATH, {
		"protocol_version": CONTRACT_VERSION,
		"type": "GAMEPLAY_READY",
		"session_id": _active_session_id
	})


func publishResult(message: Dictionary) -> void:
	if int(message.get("protocol_version", 0)) != CONTRACT_VERSION:
		return
	if str(message.get("type", "")) not in ["COMPLETED", "CANCELLED", "ERROR"]:
		return
	_write_json(RESULT_PATH, message)
	if str(message.get("session_id", "")) == _active_session_id:
		_active_session_id = ""


func getAudioEnabled() -> bool:
	_poll_audio_state()
	return _audio_enabled


func requestAudioEnabled(enabled: bool) -> void:
	_write_json(AUDIO_REQUEST_PATH, {
		"protocol_version": CONTRACT_VERSION,
		"type": "AUDIO_ENABLED_REQUEST",
		"enabled": enabled,
		"timestamp": Time.get_unix_time_from_system() * 1000000.0
	})


func _poll_request() -> void:
	_poll_audio_state()
	if not _did_report_ready:
		return
	if not FileAccess.file_exists(REQUEST_PATH):
		return
	var file := FileAccess.open(REQUEST_PATH, FileAccess.READ)
	if file == null:
		return
	var request_text := file.get_as_text()
	file.close()
	DirAccess.remove_absolute(ProjectSettings.globalize_path(REQUEST_PATH))

	var request: Variant = JSON.parse_string(request_text)
	if not request is Dictionary:
		return
	if int(request.get("protocol_version", 0)) != CONTRACT_VERSION:
		return

	match str(request.get("type", "")):
		"START":
			var payload: Variant = request.get("payload", {})
			if payload is Dictionary and int(payload.get("protocol_version", 0)) == CONTRACT_VERSION:
				_active_session_id = str(payload.get("session_id", ""))
				_frame_reported = false
				start_game.emit(payload)
		"CANCEL":
			var session_id := str(request.get("session_id", ""))
			if not session_id.is_empty():
				if session_id == _active_session_id:
					_active_session_id = ""
				cancel_game.emit(session_id)


func _poll_audio_state() -> void:
	if not FileAccess.file_exists(AUDIO_STATE_PATH):
		return
	var file := FileAccess.open(AUDIO_STATE_PATH, FileAccess.READ)
	if file == null:
		return
	var state_text := file.get_as_text()
	file.close()
	var state: Variant = JSON.parse_string(state_text)
	if not state is Dictionary or int(state.get("protocol_version", 0)) != CONTRACT_VERSION:
		return
	if str(state.get("type", "")) != "AUDIO_STATE":
		return
	var enabled: Variant = state.get("enabled")
	var timestamp := float(state.get("timestamp", 0.0))
	if not enabled is bool or timestamp < _audio_state_timestamp:
		return
	_audio_state_timestamp = timestamp
	if _audio_enabled == enabled:
		return
	_audio_enabled = enabled
	audio_enabled_changed.emit(_audio_enabled)


func _write_json(path: String, value: Dictionary) -> void:
	var absolute_path := ProjectSettings.globalize_path(path)
	var temporary_path := absolute_path + ".tmp"
	var output := FileAccess.open(temporary_path, FileAccess.WRITE)
	if output == null:
		return
	output.store_string(JSON.stringify(value))
	output.close()
	if FileAccess.file_exists(path):
		DirAccess.remove_absolute(absolute_path)
	DirAccess.rename_absolute(temporary_path, absolute_path)
