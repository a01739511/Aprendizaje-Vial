
extends ColorRect

signal event_finished

@onready var game_root: Node = get_parent().get_parent()
@onready var player = game_root.get_node("Player")
@onready var game_manager = game_root.get_node("GameManager")
@onready var school_sign: Sprite2D = $ZonaEscolarSign
@onready var speed_sign: Sprite2D = $LimiteVelocidadSign

var zone_duration := 10.0
var braking_grace_period := 3.0

var zone_time := 0.0
var grace_time := 0.0

var zone_detected := false
var zone_active := false
var completed := false
var challenge_completed := false
var speed_limit_respected := true

func configure_difficulty(level: int) -> void:
	match clampi(level, 1, 5):
		1:
			zone_duration = 10.0
			braking_grace_period = 3.0
		2:
			zone_duration = 11.0
			braking_grace_period = 2.0
		3:
			zone_duration = 12.0
			braking_grace_period = 1.6
		4:
			zone_duration = 13.0
			braking_grace_period = 1.3
		5:
			zone_duration = 14.0
			braking_grace_period = 1.0


func _process(delta):
	position.y += player.speed * delta

	if completed:
		return

	if not zone_detected:
		check_player_entry()
	elif not zone_active:
		wait_for_safe_speed(delta)
	else:
		update_active_zone(delta)


func check_player_entry():
	var player_top = player.position.y
	var player_bottom = player.position.y + player.size.y

	var zone_top = position.y
	var zone_bottom = position.y + size.y

	var player_inside = (
		player_bottom > zone_top
		and player_top < zone_bottom
	)

	if player_inside:
		start_zone()


func start_zone():
	zone_detected = true
	grace_time = 0.0
	speed_limit_respected = true
	school_sign.visible = true
	speed_sign.visible = true

	player.enter_calm_zone()

	print("Zona de calma detectada. Reduce a 20 km/h.")


func wait_for_safe_speed(delta):
	grace_time += delta

	if player.speed > player.calm_zone_speed:
		if grace_time >= braking_grace_period:
			print("No se redujo la velocidad a tiempo.")
			complete_zone()
		return

	zone_active = true
	zone_time = 0.0

	print("Velocidad adecuada. Comienza el reto de 10 segundos.")


func update_active_zone(delta):
	zone_time += delta

	if player.speed > player.calm_zone_speed:
		speed_limit_respected = false

	if zone_time >= zone_duration:
		challenge_completed = true
		complete_zone()


func complete_zone():
	if completed:
		return

	completed = true
	zone_active = false

	player.exit_calm_zone()
	school_sign.visible = false
	speed_sign.visible = false

	if challenge_completed and speed_limit_respected:
		game_manager.register_calm_zone()
		print("¡Zona de calma completada!")
	else:
		game_manager.register_missed_calm_zone()
		print("Zona de calma no respetada")

	event_finished.emit()
	queue_free()
