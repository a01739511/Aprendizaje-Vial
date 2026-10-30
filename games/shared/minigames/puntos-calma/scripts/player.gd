
extends ColorRect

signal brake_started

var speed := 300.0

var normal_speed := 300.0
var calm_zone_speed := 200.0
var crosswalk_speed := 80.0

var is_braking := false
var in_calm_zone := false
var crosswalk_active := false
var _input_enabled := false

func configure_difficulty(level: int) -> void:
	var bounded_level := clampi(level, 1, 5)
	match bounded_level:
		1: normal_speed = 300.0
		2: normal_speed = 365.0
		3: normal_speed = 410.0
		4: normal_speed = 455.0
		5: normal_speed = 500.0
	speed = normal_speed
	is_braking = false
	in_calm_zone = false
	crosswalk_active = false
	_input_enabled = true

func set_input_enabled(enabled: bool) -> void:
	_input_enabled = enabled
	if not enabled:
		release_brake()


func brake():
	if not is_braking:
		brake_started.emit()
	is_braking = true

	if crosswalk_active:
		speed = crosswalk_speed
	elif in_calm_zone:
		speed = calm_zone_speed
	else:
		speed = crosswalk_speed


func release_brake():
	is_braking = false

	if in_calm_zone:
		speed = calm_zone_speed
	else:
		speed = normal_speed


func enter_calm_zone():
	in_calm_zone = true
	print("Entrando en zona de calma. Velocidad actual: ", round(speed / 10.0), " km/h")


func exit_calm_zone():
	in_calm_zone = false

	if is_braking:
		if crosswalk_active:
			speed = crosswalk_speed
		else:
			speed = crosswalk_speed
	else:
		speed = normal_speed


func enter_crosswalk():
	crosswalk_active = true


func exit_crosswalk():
	crosswalk_active = false

	if is_braking:
		if in_calm_zone:
			speed = calm_zone_speed
		else:
			speed = crosswalk_speed


func _input(event):
	if not _input_enabled:
		return
	if event is InputEventKey:
		if event.keycode == KEY_SPACE and not event.echo:
			if event.pressed and not event.echo:
				brake()
			elif not event.pressed:
				release_brake()
	elif event is InputEventScreenTouch:
		if event.pressed:
			brake()
		else:
			release_brake()
	elif event is InputEventMouseButton and event.button_index == MOUSE_BUTTON_LEFT:
		if event.pressed:
			brake()
		else:
			release_brake()
