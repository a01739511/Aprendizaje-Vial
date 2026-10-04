extends Node2D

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
