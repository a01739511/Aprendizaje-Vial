extends SceneTree

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var consumer_root := ProjectSettings.globalize_path("res://demo/consumer_example")
	for script_name in ["multiplayer_round.gd", "individual_round.gd", "temporary_minigame_round.gd"]:
		var source := FileAccess.get_file_as_string(consumer_root.path_join("scripts/" + script_name))
		for forbidden_dependency in ["/host/", "multiplayer_shell", "MinigameContract", "CupScoring", "submit_cup_result", "get_shared_shell"]:
			if not _require(not source.contains(forbidden_dependency), "minigame %s integrates only through its connector: %s" % [script_name, forbidden_dependency]):
				return
	for package_root in [ProjectSettings.globalize_path("res://addons/vial_minigame_framework"), consumer_root.path_join("addons/vial_minigame_framework")]:
		if not _require(not FileAccess.file_exists(package_root.path_join("MinigameContract.gd")) and not FileAccess.file_exists(package_root.path_join("core/cup_scoring.gd")), "source and installed packages expose the current result contract only"):
			return
		var connector_source := FileAccess.get_file_as_string(package_root.path_join("connector/minigame_connector.gd"))
		if not _require(
			connector_source.contains("func submit_multiplayer_result(result: MultiplayerRoundResult) -> SubmissionReceiptType:")
			and not connector_source.contains("CupScoring")
			and not connector_source.contains("submit_cup_result"),
			"source and installed connector return explicit receipts without legacy conversion"
		):
			return
		if not _require(FileAccess.file_exists(package_root.path_join("core/models/result_submission_receipt.gd")), "both packages ship the explicit receipt model"):
			return
	var output: Array[String] = []
	var exit_code := OS.execute(OS.get_executable_path(), PackedStringArray(["--headless", "--path", consumer_root, "--script", "res://tests/ConnectorConsumerTest.gd"]), output, true)
	var output_text := "\n".join(output)
	if not _require(exit_code == 0 and output_text.contains("DEMO_CONNECTOR_CONSUMER_GREEN"), "standalone consumer exercises its own evaluation through the installed connector:\n" + output_text):
		return
	print("PS54_DEMO_CONNECTOR_CONSUMER_GREEN")
	quit(0)

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS54_DEMO_CONNECTOR_CONSUMER_FAIL: " + message)
		quit(1)
		return false
	return true
