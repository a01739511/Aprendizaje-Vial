extends SceneTree

func _init() -> void:
	call_deferred("_run_contract")

func _run_contract() -> void:
	var home_scene = load("res://addons/vial_minigame_framework/ui/home_hold_control.tscn")
	if not _require(home_scene != null, "home control scene loads"):
		return
	var home = home_scene.instantiate()
	root.add_child(home)
	await process_frame
	var ring = home.get_node_or_null("RingRenderer") as ColorRect
	if not _require(ring != null, "home control has a dedicated ring renderer"):
		return
	var ring_material := ring.material as ShaderMaterial
	if not _require(ring_material != null and ring_material.shader != null, "progress ring uses a shader material"):
		return
	if not _require(not home.is_processing(), "home control does not process frames while idle"):
		return

	home.press_home()
	if not _require(home.is_processing(), "progress updates only process during a hold"):
		return
	home.advance_hold(0.5)
	if not _require(is_equal_approx(home.get_hold_progress(), 0.25), "progress remains time-based"):
		return
	if not _require(is_equal_approx(float(ring_material.get_shader_parameter("progress")), 0.25), "shader receives current progress directly"):
		return

	home.release_home()
	if not _require(not home.is_processing() and home.get_hold_progress() == 0.0, "release stops progress processing and resets the ring"):
		return
	home.press_home()
	home.advance_hold(home.hold_duration)
	if not _require(not home.is_processing() and home.get_hold_progress() == 1.0, "completed hold stops processing with a full ring"):
		return
	print("PS48_HOME_HOLD_RING_RENDER_GREEN")
	quit(0)

func _require(condition: bool, message: String) -> bool:
	if not condition:
		push_error("PS48_HOME_HOLD_RING_RENDER_FAIL: " + message)
		quit(1)
		return false
	return true
