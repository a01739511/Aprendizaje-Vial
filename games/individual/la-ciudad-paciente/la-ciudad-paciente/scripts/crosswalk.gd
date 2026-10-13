extends ColorRect

signal event_finished
@onready var player = get_tree().current_scene.get_node("Player")
@onready var game_manager = get_tree().current_scene.get_node("GameManager")

var warning_distance = 600.0

var warning_active = false
var completed = false
var braking_started = false
var braking_distance = 0.0

func _process(delta: float) -> void:
	# get_parent es Main
	var speed = player.speed
	
	position.y += speed * delta
	
	check_player()
	
	if position.y > 720:
		event_finished.emit()
		# elimina de escena
		queue_free()
		
func check_player():
	if completed:
		return
	var distance = player.position.y - position.y
	
	# El jugador se acerca al cruce
	if distance <= warning_distance and distance > 0:
		if not warning_active:
			warning_active = true
			player.enter_crosswalk()
			get_tree().current_scene.get_node("CrosswalkWarning").visible = true
		
		# Registrar el primer momento que comienza a frenar
		if player.is_braking and not braking_started:
			braking_started = true
			braking_distance = distance
	
	# El cruce ya pasó al jugador
	if (position.y > player.position.y): #|| (player.is_braking == true):
		if warning_active:
			get_tree().current_scene.get_node("CrosswalkWarning").visible = false
			player.exit_crosswalk()
			
		evaluate_braking()
		completed = true

func evaluate_braking():
	if not braking_started:
		game_manager.register_missed_crosswalk()
		print("Cruce ignorado")
		return

	if braking_distance > 200:
		game_manager.register_early_braking()
		print("Frenado demasiado temprano")

	elif braking_distance >= 100:
		game_manager.register_correct_braking()
		print("¡Frenado ideal!")

	else:
		game_manager.register_late_braking()
		print("Frenado demasiado tarde")
