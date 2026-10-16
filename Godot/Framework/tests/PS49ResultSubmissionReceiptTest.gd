extends SceneTree

const ActivityConfigType = preload("res://addons/vial_minigame_framework/core/models/activity_config.gd")
const ActivityHostType = preload("res://addons/vial_minigame_framework/host/activity_host.gd")
const DefinitionType = preload("res://addons/vial_minigame_framework/core/models/minigame_definition.gd")
const ResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const PlayerType = preload("res://addons/vial_minigame_framework/core/models/player_input.gd")
const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")
const ReceiptType = preload("res://addons/vial_minigame_framework/core/models/result_submission_receipt.gd")
const ConnectorType = preload("res://addons/vial_minigame_framework/connector/minigame_connector.gd")

var _accepted_count := 0

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var host := _start_host(2)
	var receipt = host.get_active_connector().call("submit_multiplayer_result", _result(["P1", "P2"], [4, 1]))
	if not _require(receipt != null, "connector returns an explicit receipt"):
		return
	if not _require(receipt.accepted and receipt.code == 0, "valid final result is accepted"):
		return
	var scores = host.get_accumulated_scores()
	if not _require(scores.get_total("P1").points == 4 and scores.get_total("P2").points == 1, "Host accumulates supplied final points without conversion"):
		return
	for invalid_points in [0, -1, 5, 100]:
		var invalid_host := _start_host(2)
		var invalid_receipt = invalid_host.get_active_connector().submit_multiplayer_result(_result(["P1", "P2"], [invalid_points, 1]))
		if not _require(not invalid_receipt.accepted and invalid_receipt.code == ReceiptType.Code.INVALID_POINTS, "points outside 1–4 are rejected explicitly"):
			return
		if not _require(not invalid_host.is_round_complete() and invalid_host.get_accumulated_scores().get_total("P1").points == 0, "invalid points leave the round open and totals unchanged"):
			return
		if not _require(invalid_host.get_active_connector().submit_multiplayer_result(_result(["P1", "P2"], [4, 1])).accepted, "a corrected result can still finish the round"):
			return
	if not _verify_rejected_result(_result(["P1", "UNKNOWN"], [4, 1]), ReceiptType.Code.UNKNOWN_RECIPIENT):
		return
	if not _verify_rejected_result(_result(["P1", "P1"], [4, 1]), ReceiptType.Code.DUPLICATE_RECIPIENT):
		return
	if not _verify_rejected_result(_result(["P1"], [4]), ReceiptType.Code.INCOMPLETE_RESULT):
		return
	if not _verify_rejected_result(null, ReceiptType.Code.INVALID_RESULT):
		return
	var null_entry_result := _result(["P1", "P2"], [4, 1])
	null_entry_result.entries[1] = null
	if not _verify_rejected_result(null_entry_result, ReceiptType.Code.INVALID_RESULT):
		return
	var individual_host := _start_host(1)
	var individual_receipt = individual_host.get_active_connector().submit_multiplayer_result(_result(["P1"], [4]))
	if not _require(not individual_receipt.accepted and individual_receipt.code == ReceiptType.Code.WRONG_MODE and not individual_host.is_round_complete(), "individual rounds reject a multiplayer result"):
		return
	if not _require(individual_host.get_accumulated_scores() == null, "individual rejection does not create an accumulated score"):
		return
	var repeat_receipt = host.get_active_connector().submit_multiplayer_result(_result(["P1", "P2"], [1, 4]))
	if not _require(not repeat_receipt.accepted and repeat_receipt.code == ReceiptType.Code.ALREADY_SUBMITTED, "a second final result is rejected explicitly"):
		return
	if not _require(host.get_accumulated_scores().get_total("P1").points == 4 and host.get_accumulated_scores().get_total("P2").points == 1, "a repeated delivery cannot accumulate twice"):
		return
	var cancelled_host := _start_host(2)
	var cancelled_connector = cancelled_host.get_active_connector()
	cancelled_host.cancel_activity()
	var late_receipt = cancelled_connector.submit_multiplayer_result(_result(["P1", "P2"], [4, 1]))
	if not _require(not late_receipt.accepted and late_receipt.code == ReceiptType.Code.ROUND_CLOSED and cancelled_host.get_accumulated_scores() == null, "a delivery after cancellation is rejected without restoring state"):
		return
	var unbound := ConnectorType.new()
	var unbound_receipt = unbound.submit_multiplayer_result(_result(["P1", "P2"], [4, 1]))
	unbound.free()
	if not _require(not unbound_receipt.accepted and unbound_receipt.code == ReceiptType.Code.NOT_BOUND, "an unbound connector returns an explicit rejection"):
		return
	var restarted_host := _start_host(2)
	var previous_connector = restarted_host.get_active_connector()
	if not _require(restarted_host.start_activity(_config(2)).success, "a new activity can be installed"):
		return
	var stale_receipt = previous_connector.submit_multiplayer_result(_result(["P1", "P2"], [4, 1]))
	if not _require(not stale_receipt.accepted and stale_receipt.code == ReceiptType.Code.STALE_ROUND and not restarted_host.is_round_complete(), "a connector from the prior activity cannot submit into the new one"):
		return
	if not _require(restarted_host.get_accumulated_scores().get_total("P1").points == 0, "a stale delivery leaves the new activity's totals unchanged"):
		return
	for count in [2, 3, 4]:
		for team_mode in [false, true]:
			var roster_host := _start_host(count, team_mode)
			var ids: Array[String] = []
			var points: Array[int] = []
			if team_mode:
				ids.assign(["TEAM_RIGHT", "TEAM_LEFT"])
				points.assign([4, 3])
			else:
				for index in count:
					ids.append("P%d" % (index + 1))
					points.append(4 - index)
			var roster_receipt = roster_host.get_active_connector().submit_multiplayer_result(_result(ids, points))
			if not _require(roster_receipt.accepted, "complete player/team results are accepted for 2–4 participants"):
				return
			for index in ids.size():
				if not _require(roster_host.get_accumulated_scores().get_total(ids[index]).points == points[index], "final player/team points are preserved exactly"):
					return
	print("PS49_RESULT_SUBMISSION_RECEIPT_GREEN")
	quit(0)

func _verify_rejected_result(result: ResultType, expected_code: int) -> bool:
	var host := _start_host(2)
	_accepted_count = 0
	host.multiplayer_round_result_received.connect(_on_result_received)
	var receipt = host.get_active_connector().submit_multiplayer_result(result)
	if not _require(not receipt.accepted and receipt.code == expected_code and not receipt.message.is_empty(), "invalid result returns its rejection reason"):
		return false
	if not _require(not host.is_round_complete() and host.get_accumulated_scores().get_total("P1").points == 0 and host.get_accumulated_scores().get_total("P2").points == 0, "invalid delivery cannot complete a round or alter either total"):
		return false
	if not _require(_accepted_count == 0, "invalid delivery emits no accepted-result event"):
		return false
	return _require(host.get_active_connector().submit_multiplayer_result(_result(["P1", "P2"], [4, 1])).accepted, "corrected delivery is accepted after rejection")

func _on_result_received(_result: ResultType) -> void:
	_accepted_count += 1

func _start_host(count: int, team_mode: bool = false) -> ActivityHostType:
	var host := ActivityHostType.new()
	root.add_child(host)
	_require(host.start_activity(_config(count, team_mode)).success, "activity starts")
	return host

func _config(count: int, team_mode: bool = false) -> ActivityConfigType:
	var definition := DefinitionType.new()
	definition.game_id = "ps49-consumer"
	definition.scene = load("res://demo/PS01Consumer.tscn")
	var config := ActivityConfigType.new()
	config.activity_id = "ps49-%d-%s" % [count, team_mode]
	config.definition = definition
	config.team_mode = team_mode
	if count == 1:
		config.mode = ActivityConfigType.Mode.INDIVIDUAL
	for index in count:
		var player := PlayerType.new()
		player.player_id = "P%d" % (index + 1)
		player.player_name = "Player %d" % (index + 1)
		config.player_inputs.append(player)
	return config

func _result(recipient_ids: Array[String], points: Array[int]) -> ResultType:
	var result := ResultType.new()
	for index in recipient_ids.size():
		var entry := ScoreEntryType.new()
		entry.recipient_id = recipient_ids[index]
		entry.points = points[index]
		result.entries.append(entry)
	return result

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS49_RESULT_SUBMISSION_RECEIPT_FAIL: " + message)
		quit(1)
		return false
	return true
