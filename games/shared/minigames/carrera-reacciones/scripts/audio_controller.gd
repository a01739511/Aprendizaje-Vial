extends Node

const AUDIO_BUS := "CarreraReacciones"
const AUDIO_BUS_GAIN_DB := 13.9
const AUDIO_PEAK_CEILING_DB := -1.0
const MUSIC_STREAM: AudioStreamWAV = preload("res://minigames/carrera-reacciones/assets/audio/music/background_music.wav")
const MUSIC_VOLUME_DB := -1.1
const SFX_STREAMS := {
	"obstacle_warning": preload("res://minigames/carrera-reacciones/assets/audio/sfx/obstacle_warning.wav"),
	"collision": preload("res://minigames/carrera-reacciones/assets/audio/sfx/soft_collision.wav"),
	"brake": preload("res://minigames/carrera-reacciones/assets/audio/sfx/brake.wav"),
	"early_brake": preload("res://minigames/carrera-reacciones/assets/audio/sfx/early_brake_penalty.wav"),
	"victory": preload("res://minigames/carrera-reacciones/assets/audio/sfx/victory.wav"),
}
const SFX_VOLUME_DB := {
	"obstacle_warning": -5.7,
	"collision": 1.6,
	"brake": 2.0,
	"early_brake": -6.1,
	"victory": 0.5,
}
const SFX_CHANNEL_COUNT := 6

var _music_player: AudioStreamPlayer
var _music_loop_enabled := false
var _sfx_players: Array[AudioStreamPlayer] = []
var _next_sfx_player := 0
var _created_audio_bus := false


func _ready() -> void:
	_configure_audio_bus()
	_music_player = _create_audio_player("BackgroundMusicPlayer")
	_music_player.stream = MUSIC_STREAM
	_music_player.finished.connect(_on_music_finished)
	_music_player.volume_db = MUSIC_VOLUME_DB
	for index in range(SFX_CHANNEL_COUNT):
		_sfx_players.append(_create_audio_player("SfxPlayer%d" % (index + 1)))


func start_round() -> void:
	if not is_instance_valid(_music_player) or _music_player.stream == null:
		return
	_music_loop_enabled = true
	_music_player.stop()
	_music_player.play()


func stop_music() -> void:
	_music_loop_enabled = false
	if is_instance_valid(_music_player):
		_music_player.stop()


func _on_music_finished() -> void:
	if _music_loop_enabled and is_instance_valid(_music_player):
		_music_player.play()


func play_sfx(sound_name: String) -> void:
	if not SFX_STREAMS.has(sound_name) or _sfx_players.is_empty():
		return
	var player := _sfx_players[_next_sfx_player]
	_next_sfx_player = (_next_sfx_player + 1) % SFX_CHANNEL_COUNT
	player.stream = SFX_STREAMS[sound_name]
	player.volume_db = float(SFX_VOLUME_DB[sound_name])
	player.pitch_scale = 1.0
	player.stop()
	player.play()


func stop_all() -> void:
	stop_music()
	for player in _sfx_players:
		if is_instance_valid(player):
			player.stop()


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


func _create_audio_player(player_name: String) -> AudioStreamPlayer:
	var player := AudioStreamPlayer.new()
	player.name = player_name
	player.bus = AUDIO_BUS
	add_child(player)
	return player


func _exit_tree() -> void:
	stop_all()
	if _created_audio_bus:
		var bus_index := AudioServer.get_bus_index(AUDIO_BUS)
		if bus_index >= 0:
			AudioServer.remove_bus(bus_index)
		_created_audio_bus = false
