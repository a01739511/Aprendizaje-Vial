extends RefCounted

const MEMORAMA_SCENE = preload("res://scenes/minigames/TemporaryMemorama.tscn")
const REACTION_RACE_SCENE = preload("res://scenes/minigames/TemporaryReactionRace.tscn")
const INDIVIDUAL_LEVEL_SCENE = preload("res://scenes/minigames/TemporaryIndividualLevel.tscn")

## Temporary cup entries copied from Android's current selectable catalog.
const CUP_GAMES := [
	{
		"id": "memorama",
		"title": "Memorama",
		"scene": MEMORAMA_SCENE,
		"uses_turns": true,
		"min_players": 2,
		"max_players": 4,
		"team_mode_enabled": true,
		"accent": Color("#7a45a7"),
	},
	{
		"id": "carrera-reacciones",
		"title": "Carrera de Reacciones",
		"scene": REACTION_RACE_SCENE,
		"uses_turns": false,
		"min_players": 2,
		"max_players": 4,
		"team_mode_enabled": true,
		"accent": Color("#1b2dba"),
	},
]

static func get_cup_games() -> Array[Dictionary]:
	var entries: Array[Dictionary] = []
	for game in CUP_GAMES:
		entries.append(game.duplicate())
	return entries

static func get_cup_game(game_id: String) -> Dictionary:
	for game in CUP_GAMES:
		if str(game.id) == game_id:
			return game.duplicate()
	return {}

static func get_individual_level() -> Dictionary:
	return {
		"id": "nivel-individual-temporal",
		"title": "Nivel individual temporal",
		"scene": INDIVIDUAL_LEVEL_SCENE,
		"uses_turns": false,
		"min_players": 1,
		"max_players": 1,
		"team_mode_enabled": false,
		"accent": Color("#7a45a7"),
	}
