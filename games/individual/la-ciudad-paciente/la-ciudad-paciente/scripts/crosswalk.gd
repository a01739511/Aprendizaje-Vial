extends ColorRect


func _process(delta: float) -> void:
	# get_parent es Main
	var speed = get_parent().get_node("Player").speed
	
	position.y += speed * delta
	
	if position.y > 720:
		# elimina de escena
		queue_free()
