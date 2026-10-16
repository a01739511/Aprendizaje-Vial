extends SceneTree

var _hold_completed_count := 0

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var home_script = load("res://addons/vial_minigame_framework/ui/home_hold_control.gd")
	if not _require(home_script != null, "home hold control script exists"):
		return
	var home_scene: PackedScene = load("res://addons/vial_minigame_framework/ui/home_hold_control.tscn")
	if not _require(home_scene != null, "home control scene loads after its script"):
		return
	var scene_home = home_scene.instantiate()
	if not _require(scene_home != null and scene_home.get_script() == home_script, "home control scene keeps its script after direct script loading"):
		return
	scene_home.free()
	var home = home_script.new()
	if not _require(home.has_method("press_home"), "home control exposes press"):
		home.free()
		return
	if not _require(home.has_method("advance_hold"), "home control exposes hold progress"):
		home.free()
		return
	if not _require(home.has_method("release_home"), "home control exposes release"):
		home.free()
		return
	if not _require(home.has_method("get_hold_progress"), "home control exposes public progress"):
		home.free()
		return

	home.hold_completed.connect(_on_hold_completed)
	root.add_child(home)
	home.press_home()
	home.advance_hold(1.5)
	if not _require(home.get_hold_progress() > 0.0 and home.get_hold_progress() < 1.0, "hold reports partial progress"):
		return
	home.release_home()
	if not _require(home.get_hold_progress() == 0.0, "release resets ring progress"):
		return
	if not _require(not home.is_holding(), "release ends hold state"):
		return
	if not _require(_hold_completed_count == 0, "short release does not complete the hold"):
		return
	print("PS33_HOME_HOLD_RELEASE_GREEN")
	quit(0)

func _on_hold_completed() -> void:
	_hold_completed_count += 1

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS33_HOME_HOLD_RELEASE_FAIL: " + message)
		quit(1)
		return false
	return true
