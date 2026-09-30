extends Node2D

var warning_distance = 600.0
var crosswalk_warning = false
var crowsswalk_completed = false
var braking_started = false
var braking_distance = 0.0

# Called every frame. 
#'delta' is the elapsed time since the previous frame. 
func _process(delta: float) -> void: 
	# Obtiene velocidad actual de jugador
	var speed = $Player.speed
	
	for laneLine in $Road.get_children(): 
		# movimiento basado en tiempo (delta) 
		laneLine.position.y += speed * delta 
		
		if laneLine.position.y > 720: 
			laneLine.position.y = -100
	
	check_crosswalk()
	
func check_crosswalk():
	var crosswalk = $Crosswalk
	var player = $Player
	
	if crosswalk:
		var distance = player.position.y - crosswalk.position.y
	
		if distance <= warning_distance and distance > 0:
			if not crosswalk_warning:
				$CrosswalkWarning.visible = true
				crosswalk_warning = true
				crowsswalk_completed = false
				braking_started = false
				braking_distance = 0.0
			
			if $Player.is_braking and not braking_started:
				braking_started = true
				braking_distance = distance
			
		if (crosswalk.position.y > player.position.y): #|| (player.is_braking == true):
			$CrosswalkWarning.visible = false
			
			if not crowsswalk_completed: 
				evaluate_braking()
				
				crowsswalk_completed = true
				crosswalk_warning = false

func evaluate_braking():
	if not braking_started:
		$GameManager.register_missed_crosswalk()
		return

	if braking_distance > 400:
		$GameManager.register_early_braking()

	elif braking_distance >= 200:
		$GameManager.register_correct_braking()

	else:
		$GameManager.register_late_braking()
