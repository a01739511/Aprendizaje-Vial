extends Node

const AUDIO_BUS := "CiudadPaciente"
const AUDIO_BUS_GAIN_DB := 13.9
const AUDIO_PEAK_CEILING_DB := -1.0
const BACKGROUND_MUSIC_STREAM: AudioStreamMP3 = preload("res://minigames/puntos-calma/assets/audio/music/background_music.mp3")
const BACKGROUND_MUSIC_VOLUME_DB := -14.5
const BRAKE_SFX_STREAM: AudioStreamWAV = preload("res://minigames/puntos-calma/assets/audio/sfx/car_brake.wav")
const BRAKE_SFX_VOLUME_DB := -8.2
const DISTRACTION_POP_SFX_STREAM: AudioStreamWAV = preload("res://minigames/puntos-calma/assets/audio/sfx/pop_distraction.wav")
const DISTRACTION_POP_SFX_VOLUME_DB := 0.2
const DISTRACTION_SLIDE_SFX_STREAM: AudioStreamWAV = preload("res://minigames/puntos-calma/assets/audio/sfx/slide_distraction.wav")
const DISTRACTION_SLIDE_SFX_VOLUME_DB := -5.5
const DISTRACTION_POP_DEBOUNCE_MSEC := 120
const SLIDE_PLAYER_COUNT := 2

var _background_music_player: AudioStreamPlayer
var _brake_sfx_player: AudioStreamPlayer
var _distraction_pop_player: AudioStreamPlayer
var _distraction_slide_players: Array[AudioStreamPlayer] = []
var _next_slide_player_index := 0
var _last_distraction_pop_msec := -DISTRACTION_POP_DEBOUNCE_MSEC
var _created_audio_bus := false


func _ready() -> void:
	_configure_audio_bus()

	_background_music_player = _create_audio_player(
		"BackgroundMusicPlayer",
		BACKGROUND_MUSIC_STREAM
	)
	var music_stream := _background_music_player.stream as AudioStreamMP3
	if music_stream != null:
		music_stream.loop = true
	_background_music_player.volume_db = BACKGROUND_MUSIC_VOLUME_DB

	_brake_sfx_player = _create_audio_player("BrakeSfxPlayer", BRAKE_SFX_STREAM)
	_brake_sfx_player.volume_db = BRAKE_SFX_VOLUME_DB
	_distraction_pop_player = _create_audio_player(
		"DistractionPopSfxPlayer",
		DISTRACTION_POP_SFX_STREAM
	)
	_distraction_pop_player.volume_db = DISTRACTION_POP_SFX_VOLUME_DB
	for player_index in range(SLIDE_PLAYER_COUNT):
		var player := _create_audio_player(
			"DistractionSlideSfxPlayer%d" % (player_index + 1),
			DISTRACTION_SLIDE_SFX_STREAM
		)
		player.volume_db = DISTRACTION_SLIDE_SFX_VOLUME_DB
		_distraction_slide_players.append(player)


func start_round() -> void:
	stop_round()
	if is_instance_valid(_background_music_player) and _background_music_player.stream != null:
		_background_music_player.play()


func stop_round() -> void:
	if is_instance_valid(_background_music_player):
		_background_music_player.stop()
	if is_instance_valid(_brake_sfx_player):
		_brake_sfx_player.stop()
	if is_instance_valid(_distraction_pop_player):
		_distraction_pop_player.stop()
	for player in _distraction_slide_players:
		if is_instance_valid(player):
			player.stop()
	_last_distraction_pop_msec = -DISTRACTION_POP_DEBOUNCE_MSEC


func play_brake() -> void:
	if not is_instance_valid(_brake_sfx_player) or _brake_sfx_player.stream == null:
		return
	if not _brake_sfx_player.playing:
		_brake_sfx_player.play()


func play_distraction_pop() -> void:
	var now_msec := Time.get_ticks_msec()
	if now_msec - _last_distraction_pop_msec < DISTRACTION_POP_DEBOUNCE_MSEC:
		return
	_last_distraction_pop_msec = now_msec
	_play_sound(_distraction_pop_player)


func play_distraction_slide() -> void:
	if _distraction_slide_players.is_empty():
		return
	var player := _distraction_slide_players[_next_slide_player_index]
	_next_slide_player_index = (_next_slide_player_index + 1) % _distraction_slide_players.size()
	_play_sound(player)


func _configure_audio_bus() -> void:
	var bus_index := AudioServer.get_bus_index(AUDIO_BUS)
	if bus_index < 0:
		AudioServer.add_bus()
		bus_index = AudioServer.bus_count - 1
		AudioServer.set_bus_name(bus_index, AUDIO_BUS)
		AudioServer.set_bus_send(bus_index, "Master")
		_created_audio_bus = true

	var limiter_index := -1
	for effect_index in range(AudioServer.get_bus_effect_count(bus_index)):
		if AudioServer.get_bus_effect(bus_index, effect_index) is AudioEffectLimiter:
			limiter_index = effect_index
			break
	if limiter_index < 0:
		var limiter := AudioEffectLimiter.new()
		limiter.threshold_db = AUDIO_PEAK_CEILING_DB
		limiter.ceiling_db = AUDIO_PEAK_CEILING_DB
		AudioServer.add_bus_effect(bus_index, limiter)
		limiter_index = AudioServer.get_bus_effect_count(bus_index) - 1
	else:
		var limiter := AudioServer.get_bus_effect(bus_index, limiter_index) as AudioEffectLimiter
		limiter.threshold_db = AUDIO_PEAK_CEILING_DB
		limiter.ceiling_db = AUDIO_PEAK_CEILING_DB
	AudioServer.set_bus_effect_enabled(bus_index, limiter_index, true)
	AudioServer.set_bus_volume_db(bus_index, AUDIO_BUS_GAIN_DB)


func _create_audio_player(player_name: String, stream: AudioStream) -> AudioStreamPlayer:
	var player := AudioStreamPlayer.new()
	player.name = player_name
	player.bus = AUDIO_BUS
	player.stream = stream
	add_child(player)
	return player


func _play_sound(player: AudioStreamPlayer) -> void:
	if not is_instance_valid(player) or player.stream == null:
		return
	player.stop()
	player.play()


func _exit_tree() -> void:
	stop_round()
	if _created_audio_bus:
		var bus_index := AudioServer.get_bus_index(AUDIO_BUS)
		if bus_index >= 0:
			AudioServer.remove_bus(bus_index)
		_created_audio_bus = false
