extends Node

signal start_game(payload: Dictionary)
signal cancel_game(session_id: String)

const SINGLETON_NAME := "AprendizajeVialProtocol"
const CONTRACT_VERSION := 1
const REQUEST_PATH := "user://aprendizaje_vial_request.json"
const RESULT_PATH := "user://aprendizaje_vial_result.json"
const READY_PATH := "user://aprendizaje_vial_ready.json"

var _poll_timer: Timer
var _did_report_ready := false


func _enter_tree() -> void:
	if not Engine.has_singleton(SINGLETON_NAME):
		Engine.register_singleton(SINGLETON_NAME, self)


func _ready() -> void:
	_poll_timer = Timer.new()
	_poll_timer.wait_time = 0.08
	_poll_timer.timeout.connect(_poll_request)
	add_child(_poll_timer)
	_poll_timer.start()


func _exit_tree() -> void:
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


func publishResult(message: Dictionary) -> void:
	if int(message.get("protocol_version", 0)) != CONTRACT_VERSION:
		return
	if str(message.get("type", "")) not in ["COMPLETED", "CANCELLED", "ERROR"]:
		return
	_write_json(RESULT_PATH, message)


func _poll_request() -> void:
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
				start_game.emit(payload)
		"CANCEL":
			var session_id := str(request.get("session_id", ""))
			if not session_id.is_empty():
				cancel_game.emit(session_id)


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
