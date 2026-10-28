extends CanvasLayer

@onready var score_label = $ScorePanel/Score
@onready var speed_label = $SpeedPanel/Speed
@onready var multiplier_label = $MultiplierPanel/Multiplier

@onready var game_manager = get_parent().get_node("GameManager")
@onready var player = get_parent().get_node("Player")

func _ready():
	game_manager.score_changed.connect(update_score)
	game_manager.multiplier_changed.connect(update_multiplier)
	game_manager.target_changed.connect(_on_target_changed)
	get_viewport().size_changed.connect(_layout_interface)

	update_score(game_manager.score)
	update_multiplier(game_manager.patience_multiplier)
	_layout_interface()

func _process(_delta):
	update_speed()

func update_score(new_score):
	score_label.text = "☻ %d / %d" % [new_score, game_manager.target_score]

func _on_target_changed(_new_target: int) -> void:
	update_score(game_manager.score)

func _layout_interface() -> void:
	var viewport_size: Vector2 = get_viewport().get_visible_rect().size
	$ScorePanel.position = Vector2(20.0, 20.0)
	$SpeedPanel.position = Vector2((viewport_size.x - $SpeedPanel.size.x) * 0.5, 28.0)
	$MultiplierPanel.position = Vector2(viewport_size.x - $MultiplierPanel.size.x - 20.0, 20.0)
	$BrakeHint.position = Vector2(8.0, viewport_size.y - $BrakeHint.size.y - 11.0)

func update_speed():
	var speed_kmh = round(player.speed / 10.0)
	speed_label.text = str(speed_kmh)

func update_multiplier(new_multiplier):
	multiplier_label.text = "× " + str(new_multiplier)
