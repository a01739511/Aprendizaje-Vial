extends CanvasLayer

@onready var score_label = $ScorePanel/Score
@onready var speed_label = $SpeedPanel/Speed
@onready var multiplier_label = $MultiplierPanel/Multiplier

@onready var game_manager = get_parent().get_node("GameManager")
@onready var player = get_parent().get_node("Player")

func _ready():
	game_manager.score_changed.connect(update_score)
	game_manager.multiplier_changed.connect(update_multiplier)

	update_score(game_manager.score)
	update_multiplier(game_manager.patience_multiplier)

func _process(_delta):
	update_speed()

func update_score(new_score):
	score_label.text = "✩ " + str(new_score)

func update_speed():
	if player.is_braking:
		speed_label.text = "8"
	else:
		speed_label.text = "30"

func update_multiplier(new_multiplier):
	multiplier_label.text = "× " + str(new_multiplier)
