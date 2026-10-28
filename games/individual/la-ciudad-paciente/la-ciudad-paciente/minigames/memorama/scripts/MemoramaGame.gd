extends Node
class_name MemoramaGame

const MemoryCardScript = preload("res://minigames/memorama/scripts/MemoryCard.gd")
const MinigameConnectorType = preload("res://addons/vial_minigame_framework/connector/minigame_connector.gd")
const RoundContextType = preload("res://addons/vial_minigame_framework/core/models/round_context.gd")
const MultiplayerRoundResultType = preload("res://addons/vial_minigame_framework/core/models/multiplayer_round_result.gd")
const ScoreEntryType = preload("res://addons/vial_minigame_framework/core/models/score_entry.gd")

const BACKGROUND := Color("#10142c")
const BACKGROUND_MUSIC_PATH := "res://minigames/memorama/assets/audio/music/background_music.mp3"
const BACKGROUND_MUSIC_VOLUME_DB := -2.5
const CARD_FLIP_VOLUME_DB := 10.4
const MEMORAMA_AUDIO_BUS := "Memorama"
# +13.9 dB aligns this mix's -26 LUFS music with Android music at -12.1 LUFS.
const MEMORAMA_MIX_GAIN_DB := 13.9
const MEMORAMA_PEAK_CEILING_DB := -1.0
const CARD_FLIP_SFX_PATH := "res://minigames/memorama/assets/audio/sfx/card_flip.wav"
const MATCH_CORRECT_SFX_PATH := "res://minigames/memorama/assets/audio/sfx/match_correct.wav"
const MATCH_INCORRECT_SFX_PATH := "res://minigames/memorama/assets/audio/sfx/match_incorrect.wav"
const TABLET_BOARD_HEIGHT_RATIO := 0.85
const MOBILE_BOARD_HEIGHT_RATIO := 0.92
const MOBILE_SHORT_EDGE_THRESHOLD := 600.0
const DEFINITIONS: Array[Dictionary] = [
	{"definition_id": "evitar_la_prisa", "text": "Evitar la prisa", "definition_texture": preload("res://minigames/memorama/assets/art/definitions/evitar_la_prisa.png"), "icon_texture": preload("res://minigames/memorama/assets/art/icons/evitar_la_prisa.png")},
	{"definition_id": "observar_antes_de_avanzar", "text": "Observar antes de avanzar", "definition_texture": preload("res://minigames/memorama/assets/art/definitions/observar_antes_de_avanzar.png"), "icon_texture": preload("res://minigames/memorama/assets/art/icons/observar_antes_de_avanzar.png")},
	{"definition_id": "respetar_las_senales", "text": "Respetar las señales", "definition_texture": preload("res://minigames/memorama/assets/art/definitions/respetar_las_senales.png"), "icon_texture": preload("res://minigames/memorama/assets/art/icons/respetar_las_senales.png")},
	{"definition_id": "compartir_el_camino", "text": "Compartir el camino", "definition_texture": preload("res://minigames/memorama/assets/art/definitions/compartir_el_camino.png"), "icon_texture": preload("res://minigames/memorama/assets/art/icons/compartir_el_camino.png")},
	{"definition_id": "evitar_distracciones", "text": "Evitar distracciones", "definition_texture": preload("res://minigames/memorama/assets/art/definitions/evitar_distracciones.png"), "icon_texture": preload("res://minigames/memorama/assets/art/icons/evitar_distracciones.png")},
	{"definition_id": "hacerse_visible", "text": "Hacerse visible", "definition_texture": preload("res://minigames/memorama/assets/art/definitions/hacerse_visible.png"), "icon_texture": preload("res://minigames/memorama/assets/art/icons/hacerse_visible.png")},
	{"definition_id": "avanzar_con_paciencia", "text": "Avanzar con paciencia", "definition_texture": preload("res://minigames/memorama/assets/art/definitions/avanzar_con_paciencia.png"), "icon_texture": preload("res://minigames/memorama/assets/art/icons/avanzar_con_paciencia.png")},
	{"definition_id": "pensar_en_comunidad", "text": "Pensar en comunidad", "definition_texture": preload("res://minigames/memorama/assets/art/definitions/pensar_en_comunidad.png"), "icon_texture": preload("res://minigames/memorama/assets/art/icons/pensar_en_comunidad.png")},
	{"definition_id": "crear_habitos_seguros", "text": "Crear hábitos seguros", "definition_texture": preload("res://minigames/memorama/assets/art/definitions/crear_habitos_seguros.png"), "icon_texture": preload("res://minigames/memorama/assets/art/icons/crear_habitos_seguros.png")},
	{"definition_id": "respetar_al_peaton", "text": "Respetar al peatón", "definition_texture": preload("res://minigames/memorama/assets/art/definitions/respetar_al_peaton.png"), "icon_texture": preload("res://minigames/memorama/assets/art/icons/respetar_al_peaton.png")},
]

var _ui_root: Control
var _grid: GridContainer
var _cards: Array[MemoryCard] = []
var _player_ids: Array[String] = []
var _open_cards: Array[int] = []
var _pairs_found := 0
var _resolving_turn := false
var _is_completed := false
var _round_context: RoundContextType
var _round_points: Dictionary = {}
var _connector: MinigameConnectorType
var _background_music_player: AudioStreamPlayer
var _card_flip_players: Array[AudioStreamPlayer] = []
var _match_correct_player: AudioStreamPlayer
var _match_incorrect_player: AudioStreamPlayer
var _created_audio_bus := false


func _ready() -> void:
	_create_interface()
	_setup_audio()
	if not bool(get_meta("vial_startup_warmup", false)):
		_start_background_music()
	get_viewport().size_changed.connect(_layout_interface)
	_connector = get_node_or_null("Connector") as MinigameConnectorType
	if _connector != null:
		_connector.round_context_received.connect(_on_round_context_received)
	call_deferred("_layout_interface")

func _exit_tree() -> void:
	_stop_audio()


func _on_round_context_received(context: RoundContextType) -> void:
	_round_context = context
	_on_game_started()


func _on_game_started() -> void:
	_resolving_turn = false
	_is_completed = false
	_open_cards.clear()
	_pairs_found = 0
	_round_points.clear()
	_player_ids = _connector.get_active_player_ids() if _connector != null else []
	if _connector != null:
		for recipient_id in _connector.get_score_recipient_ids():
			_round_points[recipient_id] = 0
	_build_deck()
	_layout_interface()
	if OS.get_cmdline_user_args().has("--showcase-static"):
		call_deferred("_run_static_showcase")
	elif OS.get_cmdline_user_args().has("--showcase"):
		call_deferred("_run_visual_showcase")

func get_card_count() -> int:
	return _cards.size()

func _score_recipient(player_id: String) -> String:
	if _connector == null:
		return player_id
	return _connector.get_score_recipient_id(player_id)

func _active_player_index() -> int:
	if _connector == null:
		return -1
	var active_id: String = _connector.get_active_player_id()
	return _player_ids.find(active_id)

func _create_interface() -> void:
	var canvas := CanvasLayer.new()
	canvas.layer = 1
	add_child(canvas)

	_ui_root = Control.new()
	_ui_root.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	_ui_root.mouse_filter = Control.MOUSE_FILTER_PASS
	canvas.add_child(_ui_root)

	var background := ColorRect.new()
	background.color = BACKGROUND
	background.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	background.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_ui_root.add_child(background)

	var glow := ColorRect.new()
	glow.color = Color("#32183f")
	glow.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	glow.mouse_filter = Control.MOUSE_FILTER_IGNORE
	glow.modulate.a = 0.32
	_ui_root.add_child(glow)

	_grid = GridContainer.new()
	_grid.columns = 5
	_grid.add_theme_constant_override("h_separation", 28)
	_grid.add_theme_constant_override("v_separation", 28)
	_ui_root.add_child(_grid)


func _setup_audio() -> void:
	_configure_audio_bus()
	_background_music_player = _create_audio_player("BackgroundMusicPlayer", BACKGROUND_MUSIC_PATH)
	var music_stream := _background_music_player.stream as AudioStreamMP3
	if music_stream != null:
		music_stream.loop = true
		_background_music_player.volume_db = BACKGROUND_MUSIC_VOLUME_DB + MEMORAMA_MIX_GAIN_DB

	for player_index in range(2):
		var card_flip_player := _create_audio_player("CardFlipPlayer%d" % (player_index + 1), CARD_FLIP_SFX_PATH)
		card_flip_player.volume_db = CARD_FLIP_VOLUME_DB + MEMORAMA_MIX_GAIN_DB
		_card_flip_players.append(card_flip_player)
	_match_correct_player = _create_audio_player("MatchCorrectPlayer", MATCH_CORRECT_SFX_PATH)
	_match_correct_player.volume_db = MEMORAMA_MIX_GAIN_DB
	_match_incorrect_player = _create_audio_player("MatchIncorrectPlayer", MATCH_INCORRECT_SFX_PATH)
	_match_incorrect_player.volume_db = MEMORAMA_MIX_GAIN_DB


func _start_background_music() -> void:
	if not is_instance_valid(_background_music_player) or _background_music_player.stream == null:
		return
	_background_music_player.play()


func _configure_audio_bus() -> void:
	var bus_index := AudioServer.get_bus_index(MEMORAMA_AUDIO_BUS)
	if bus_index < 0:
		AudioServer.add_bus()
		bus_index = AudioServer.bus_count - 1
		AudioServer.set_bus_name(bus_index, MEMORAMA_AUDIO_BUS)
		AudioServer.set_bus_send(bus_index, "Master")
		_created_audio_bus = true

	var limiter_index := -1
	for effect_index in range(AudioServer.get_bus_effect_count(bus_index)):
		if AudioServer.get_bus_effect(bus_index, effect_index) is AudioEffectLimiter:
			limiter_index = effect_index
			break
	if limiter_index < 0:
		var limiter := AudioEffectLimiter.new()
		limiter.threshold_db = MEMORAMA_PEAK_CEILING_DB
		limiter.ceiling_db = MEMORAMA_PEAK_CEILING_DB
		AudioServer.add_bus_effect(bus_index, limiter)
		limiter_index = AudioServer.get_bus_effect_count(bus_index) - 1
	else:
		var limiter := AudioServer.get_bus_effect(bus_index, limiter_index) as AudioEffectLimiter
		limiter.threshold_db = MEMORAMA_PEAK_CEILING_DB
		limiter.ceiling_db = MEMORAMA_PEAK_CEILING_DB
	AudioServer.set_bus_effect_enabled(bus_index, limiter_index, true)
	AudioServer.set_bus_volume_db(bus_index, 0.0)


func _create_audio_player(player_name: String, stream_path: String) -> AudioStreamPlayer:
	var player := AudioStreamPlayer.new()
	player.name = player_name
	player.bus = MEMORAMA_AUDIO_BUS
	add_child(player)
	if ResourceLoader.exists(stream_path):
		player.stream = ResourceLoader.load(stream_path) as AudioStream
	return player


func _play_sound(player: AudioStreamPlayer) -> void:
	if player == null or player.stream == null:
		return
	player.stop()
	player.play()


func _play_card_flip() -> void:
	for player in _card_flip_players:
		if player.stream != null and not player.playing:
			player.play()
			return
	if not _card_flip_players.is_empty() and _card_flip_players[0].stream != null:
		_card_flip_players[0].stop()
		_card_flip_players[0].play()

func _stop_audio() -> void:
	if is_instance_valid(_background_music_player):
		_background_music_player.stop()
	for player in _card_flip_players:
		if is_instance_valid(player):
			player.stop()
	for player in [_match_correct_player, _match_incorrect_player]:
		if is_instance_valid(player):
			player.stop()
	if _created_audio_bus:
		var bus_index := AudioServer.get_bus_index(MEMORAMA_AUDIO_BUS)
		if bus_index > 0:
			AudioServer.remove_bus(bus_index)
		_created_audio_bus = false


func _standalone_player_count() -> int:
	var player_count := 4
	for argument in OS.get_cmdline_user_args():
		if argument.begins_with("--players="):
			player_count = int(argument.trim_prefix("--players="))
	return player_count


func _standalone_team_mode() -> bool:
	for argument in OS.get_cmdline_user_args():
		if argument == "--team-mode" or argument == "--team-mode=true":
			return true
	return false


func _build_deck() -> void:
	for card in _cards:
		if is_instance_valid(card):
			card.queue_free()
	_cards.clear()
	for child in _grid.get_children():
		_grid.remove_child(child)
		child.queue_free()

	var deck: Array[Dictionary] = []
	for definition in DEFINITIONS:
		deck.append({"definition": definition, "kind": "definition"})
		deck.append({"definition": definition, "kind": "icon"})
	if _round_context == null:
		deck.shuffle()
	else:
		var random := RandomNumberGenerator.new()
		random.seed = _round_context.activity_seed + _round_context.round_index
		for index in range(deck.size() - 1, 0, -1):
			var swap_index := random.randi_range(0, index)
			var card := deck[index]
			deck[index] = deck[swap_index]
			deck[swap_index] = card
	for card_index in range(deck.size()):
		var card: MemoryCard = MemoryCardScript.new()
		card.configure(card_index, deck[card_index]["definition"], str(deck[card_index]["kind"]))
		card.card_selected.connect(_on_card_selected)
		_grid.add_child(card)
		_cards.append(card)


func _layout_interface() -> void:
	if _ui_root == null or _grid == null:
		return
	var viewport_size := get_viewport().get_visible_rect().size
	if viewport_size.x <= 0.0 or viewport_size.y <= 0.0:
		return
	var window_size := DisplayServer.window_get_size()
	var board_height_ratio := (
		MOBILE_BOARD_HEIGHT_RATIO
		if minf(window_size.x, window_size.y) < MOBILE_SHORT_EDGE_THRESHOLD
		else TABLET_BOARD_HEIGHT_RATIO
	)
	var max_board_height := viewport_size.y * board_height_ratio
	var gap := int(clampf(minf(viewport_size.x * 0.011, max_board_height * 0.025), 0.0, 30.0))
	_grid.add_theme_constant_override("h_separation", gap)
	_grid.add_theme_constant_override("v_separation", gap)
	var game_region := Rect2(Vector2.ZERO, viewport_size)
	if _connector != null:
		var connector_region: Rect2 = _connector.get_game_region_rect()
		if connector_region.size.x > 0.0 and connector_region.size.y > 0.0:
			game_region = connector_region
	var available_width := maxf(0.0, game_region.size.x)
	var available_card_width := maxf(0.0, (available_width - float(gap * 4)) / 5.0)
	var available_card_height := maxf(0.0, (max_board_height - float(gap * 3)) / 4.0)
	var card_size := floorf(minf(
		available_card_width,
		available_card_height
	))
	card_size = maxf(card_size, 0.0)
	var board_size := Vector2(card_size * 5.0 + gap * 4.0, card_size * 4.0 + gap * 3.0)
	var centered_x := (viewport_size.x - board_size.x) * 0.5
	_grid.position = Vector2(centered_x, (viewport_size.y - board_size.y) * 0.5)
	_grid.size = board_size
	for card in _cards:
		card.set_card_size(Vector2(card_size, card_size))


func _on_card_selected(card_index: int) -> void:
	if _resolving_turn or _is_completed or card_index < 0 or card_index >= _cards.size():
		return
	var card := _cards[card_index]
	if card.is_revealed() or card.is_matched():
		return
	card.reveal()
	_play_card_flip()
	_open_cards.append(card_index)
	if _open_cards.size() == 2:
		_resolve_turn()


func _run_visual_showcase() -> void:
	var definition_index := -1
	var icon_index := -1
	var wrong_definition_index := -1
	var wrong_icon_index := -1
	for card_index in range(_cards.size()):
		if _cards[card_index].definition_id() == "respetar_las_senales":
			if _cards[card_index].card_kind() == "definition":
				definition_index = card_index
			else:
				icon_index = card_index
		elif _cards[card_index].definition_id() == "evitar_la_prisa" and _cards[card_index].card_kind() == "definition":
			wrong_definition_index = card_index
		elif _cards[card_index].definition_id() == "compartir_el_camino" and _cards[card_index].card_kind() == "icon":
			wrong_icon_index = card_index
	if definition_index < 0 or icon_index < 0 or wrong_definition_index < 0 or wrong_icon_index < 0:
		return
	await get_tree().create_timer(0.7).timeout
	if not is_inside_tree():
		return
	_cards[definition_index].emit_signal("pressed")
	await get_tree().create_timer(0.7).timeout
	if not is_inside_tree():
		return
	_cards[icon_index].emit_signal("pressed")
	await get_tree().create_timer(0.7).timeout
	if not is_inside_tree():
		return
	_cards[wrong_definition_index].emit_signal("pressed")
	await get_tree().create_timer(0.7).timeout
	if not is_inside_tree():
		return
	_cards[wrong_icon_index].emit_signal("pressed")


func _run_static_showcase() -> void:
	var correct_definition: MemoryCard
	var correct_icon: MemoryCard
	var wrong_definition: MemoryCard
	var wrong_icon: MemoryCard
	for card in _cards:
		if card.definition_id() == "respetar_las_senales":
			if card.card_kind() == "definition":
				correct_definition = card
			else:
				correct_icon = card
		elif card.definition_id() == "evitar_la_prisa":
			if card.card_kind() == "definition":
				wrong_definition = card
		elif card.definition_id() == "compartir_el_camino" and card.card_kind() == "icon":
			wrong_icon = card
	if correct_definition == null or correct_icon == null or wrong_definition == null or wrong_icon == null:
		return
	correct_definition.reveal()
	correct_icon.reveal()
	correct_definition.mark_matched()
	correct_icon.mark_matched()
	wrong_definition.reveal()
	wrong_icon.reveal()
	wrong_definition.mark_wrong()
	wrong_icon.mark_wrong()


func _resolve_turn() -> void:
	_resolving_turn = true
	var first_index := _open_cards[0]
	var second_index := _open_cards[1]
	var first_card := _cards[first_index]
	var second_card := _cards[second_index]
	var active_player_index := _active_player_index()
	var same_pair := first_card.definition_id() == second_card.definition_id() and first_card.card_kind() != second_card.card_kind()
	await get_tree().create_timer(0.28).timeout
	if not is_inside_tree() or _is_completed:
		return

	if same_pair:
		_play_sound(_match_correct_player)
		first_card.mark_matched()
		second_card.mark_matched()
		_pairs_found += 1
		_record_point(active_player_index)
		_open_cards.clear()
		if _pairs_found == DEFINITIONS.size():
			_complete_game()
		else:
			_resolving_turn = false
		return

	_play_sound(_match_incorrect_player)
	first_card.mark_wrong()
	second_card.mark_wrong()
	await get_tree().create_timer(0.95).timeout
	if not is_inside_tree() or _is_completed:
		return
	if first_index < _cards.size():
		_cards[first_index].conceal()
		_play_card_flip()
	if second_index < _cards.size():
		_cards[second_index].conceal()
		_play_card_flip()
	_open_cards.clear()
	if _connector != null:
		_connector.request_next_turn()
	_resolving_turn = false


func _complete_game() -> void:
	_resolving_turn = false
	_is_completed = true
	if is_instance_valid(_background_music_player):
		_background_music_player.stop()
	if is_instance_valid(_match_correct_player) and _match_correct_player.playing:
		await _match_correct_player.finished
	if not is_inside_tree():
		return
	_stop_audio()
	_submit_result()

func _record_point(player_index: int) -> void:
	if player_index < 0 or player_index >= _player_ids.size():
		return
	var player_id := _player_ids[player_index]
	var recipient_id := _score_recipient(player_id)
	_round_points[recipient_id] = int(_round_points.get(recipient_id, 0)) + 1
	if _connector != null:
		_connector.notify_points_awarded(player_id, 1)

func _submit_result():
	if _connector == null or _round_context == null or _connector.is_individual_mode():
		return null
	var result := result_from_internal_scores(_connector.get_score_recipient_ids(), _round_points)
	if result == null:
		return null
	return _connector.submit_multiplayer_result(result)

## Converts Memorama's local pair counts to the framework's 4–1 placement points.
## Equal local scores share the occupied rank's points; the next rank skips places.
static func result_from_internal_scores(
		recipient_ids: Array[String],
		internal_scores: Dictionary
) -> MultiplayerRoundResultType:
	if recipient_ids.size() < 2 or recipient_ids.size() > 4 or internal_scores.size() != recipient_ids.size():
		return null

	var seen: Dictionary = {}
	var ranked: Array[Dictionary] = []
	for recipient_id in recipient_ids:
		if recipient_id.strip_edges().is_empty() or seen.has(recipient_id) or not internal_scores.has(recipient_id):
			return null
		var local_score: Variant = internal_scores[recipient_id]
		if typeof(local_score) != TYPE_INT or int(local_score) < 0:
			return null
		seen[recipient_id] = true
		ranked.append({"recipient_id": recipient_id, "score": int(local_score)})

	ranked.sort_custom(func(left: Dictionary, right: Dictionary) -> bool:
		return int(left.score) > int(right.score)
	)

	var result := MultiplayerRoundResultType.new()
	var previous_score := -1
	var previous_points := 0
	for index in ranked.size():
		var local_score: int = int(ranked[index].score)
		var cup_points := previous_points if index > 0 and local_score == previous_score else 4 - index
		if cup_points < 1:
			return null
		var entry := ScoreEntryType.new()
		entry.recipient_id = str(ranked[index].recipient_id)
		entry.points = cup_points
		result.entries.append(entry)
		previous_score = local_score
		previous_points = cup_points

	return result
