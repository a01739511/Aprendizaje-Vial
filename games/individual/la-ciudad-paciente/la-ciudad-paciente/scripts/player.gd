extends ColorRect


var speed = 300.0
var normal_speed = 300.0

var brake_speed = 80.0
var is_braking = false

func brake():
	is_braking = true
	speed = brake_speed

func release_brake():
	is_braking = false
	speed = normal_speed
	
func _input(event):
	if event is InputEventKey:
		if event.pressed and event.keycode == KEY_SPACE:
			brake()
			
		if not event.pressed and event.keycode == KEY_SPACE:
			release_brake()
