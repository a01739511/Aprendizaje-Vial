extends SceneTree

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var framework_root := ProjectSettings.globalize_path("res://")
	var consumer_root := framework_root.path_join("demo/consumer_example")
	var source_addon := framework_root.path_join("addons/vial_minigame_framework")
	var installed_addon := consumer_root.path_join("addons/vial_minigame_framework")
	if not _require(FileAccess.file_exists(consumer_root.path_join("project.godot")), "clean consumer has its own project file"):
		return
	if not _require(FileAccess.file_exists(consumer_root.path_join("scenes/Main.tscn")), "clean consumer has its own main scene"):
		return
	var source_files: Dictionary = {}
	var installed_files: Dictionary = {}
	_collect_files(source_addon, "", source_files)
	_collect_files(installed_addon, "", installed_files)
	if not _require(source_files.size() == installed_files.size(), "consumer contains an exact add-on copy"):
		return
	for relative_path in source_files:
		if not _require(installed_files.has(relative_path), "consumer package includes %s" % relative_path):
			return
		if not _require(source_files[relative_path] == installed_files[relative_path], "consumer package file matches source: %s" % relative_path):
			return
	if not _require(_has_no_absolute_repo_references(consumer_root), "consumer scripts and scenes do not depend on absolute repository paths"):
		return
	if not _run_consumer_mode(consumer_root, "--verify", "PS44_CLEAN_CONSUMER_MULTIPLAYER_GREEN"):
		return
	if not _run_consumer_mode(consumer_root, "--verify-individual", "PS44_CLEAN_CONSUMER_INDIVIDUAL_GREEN"):
		return
	print("PS44_CLEAN_CONSUMER_PROJECT_GREEN")
	quit(0)

func _collect_files(current_path: String, relative_prefix: String, result: Dictionary) -> void:
	var directory := DirAccess.open(current_path)
	if directory == null:
		return
	for file_name in directory.get_files():
		var absolute_path := current_path.path_join(file_name)
		var relative_path := file_name if relative_prefix.is_empty() else relative_prefix.path_join(file_name)
		result[relative_path] = _package_file_fingerprint(absolute_path)
	for directory_name in directory.get_directories():
		var child_prefix := directory_name if relative_prefix.is_empty() else relative_prefix.path_join(directory_name)
		_collect_files(current_path.path_join(directory_name), child_prefix, result)

func _package_file_fingerprint(path: String) -> String:
	if not path.ends_with(".import"):
		return FileAccess.get_md5(path)
	var contents := FileAccess.get_file_as_string(path)
	var project_uid := RegEx.new()
	project_uid.compile("uid=\"[^\"]+\"")
	contents = project_uid.sub(contents, "uid=\"<project-local>\"", true)
	return contents.md5_text()

func _has_no_absolute_repo_references(root_path: String) -> bool:
	var stack: Array[String] = [root_path]
	while not stack.is_empty():
		var current_path: String = stack.pop_back()
		var directory := DirAccess.open(current_path)
		if directory == null:
			continue
		for directory_name in directory.get_directories():
			if directory_name != ".godot":
				stack.append(current_path.path_join(directory_name))
		for file_name in directory.get_files():
			if not file_name.ends_with(".gd") and not file_name.ends_with(".tscn") and file_name != "project.godot":
				continue
			var file := FileAccess.open(current_path.path_join(file_name), FileAccess.READ)
			if file == null:
				continue
			var contents := file.get_as_text()
			if contents.contains("C:/Users/") or contents.contains("C:\\Users\\") or contents.contains("res://../../"):
				return false
	return true

func _run_consumer_mode(consumer_root: String, argument: String, success_marker: String) -> bool:
	var output: Array[String] = []
	var exit_code := OS.execute(
		OS.get_executable_path(),
		PackedStringArray(["--headless", "--path", consumer_root, "--", argument]),
		output,
		true
	)
	var output_text := "\n".join(output)
	if exit_code != 0 or not output_text.contains(success_marker):
		push_error("PS44_CLEAN_CONSUMER_PROJECT_FAIL: child Godot run %s failed (%d):\n%s" % [argument, exit_code, output_text])
		quit(1)
		return false
	print(output_text)
	return true

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS44_CLEAN_CONSUMER_PROJECT_FAIL: " + message)
		quit(1)
		return false
	return true
