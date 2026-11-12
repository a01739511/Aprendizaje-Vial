
extends ColorRect

var speed := 300.0

var normal_speed := 300.0
var calm_zone_speed := 200.0
var crosswalk_speed := 80.0

var is_braking := false
var in_calm_zone := false
var crosswalk_active := false


func brake():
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
	if event is InputEventKey:
		if event.keycode == KEY_SPACE:
			if event.pressed and not event.echo:
				brake()
			elif not event.pressed:
				release_brake()
