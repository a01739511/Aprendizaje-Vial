# ------------------------------------------------------------------------------
# sfx.gd
# Música de fondo y efectos de sonido propios del minijuego. Es un nodo hijo de
# la escena: el minijuego crea y libera sus reproductores (regla del marco).
# La música usa un bus limitado enviado a Master; los SFX conservan su nivel y
# también siguen el silencio global del marco sobre Master.
# Autor: Javier Sebastián Hernández García
# Fecha: 22/09/2026 (integración al marco Aprendizaje Vial: 29/10/2026)
# ------------------------------------------------------------------------------
extends Node

const BASE := "res://minigames/cruza-calle/assets/sounds/%s.wav"
const AUDIO_BUS := "CruzaCalle"
const AUDIO_BUS_GAIN_DB := 13.9
const AUDIO_PEAK_CEILING_DB := -1.0
const MUSIC_STREAM: AudioStreamMP3 = preload(
	"res://minigames/cruza-calle/assets/sounds/background_music.mp3"
)
const MUSIC_VOLUME_DB := -12.5
const CHANNELS := 6
const NAMES := ["hop", "hit", "bonus", "ped_beep", "horn", "start", "win"]

var enabled := true
var _streams := {}
var _players: Array[AudioStreamPlayer] = []
var _music_player: AudioStreamPlayer
var _next := 0
var _created_audio_bus := false


func _ready() -> void:
	_configure_audio_bus()
	for n in NAMES:
		_streams[n] = load(BASE % n)
	_music_player = _create_audio_player("BackgroundMusicPlayer", AUDIO_BUS)
	var loop_stream := MUSIC_STREAM.duplicate() as AudioStreamMP3
	loop_stream.loop = true
	_music_player.stream = loop_stream
	_music_player.volume_db = MUSIC_VOLUME_DB
	for i in CHANNELS:
		var p := AudioStreamPlayer.new()
		p.bus = "Master"
		add_child(p)
		_players.append(p)


## Inicia la música al recibir el contexto real de una ronda, nunca durante el
## precalentamiento fuera de pantalla.
func start_round() -> void:
	if enabled and is_instance_valid(_music_player) and _music_player.stream != null:
		_music_player.stop()
		_music_player.play()


## Detiene solo la música, conservando los efectos de cierre de ronda.
func stop_music() -> void:
	if is_instance_valid(_music_player):
		_music_player.stop()


## Reproduce un efecto.
## sound: nombre; volume_db: volumen; pitch_var: variación aleatoria de tono.
## Complejidad: O(1).
func play(sound: String, volume_db: float = 0.0, pitch_var: float = 0.0) -> void:
	if enabled and _streams.has(sound) and not _players.is_empty():
		var p := _players[_next]
		_next = (_next + 1) % CHANNELS
		p.stream = _streams[sound]
		p.volume_db = volume_db
		p.pitch_scale = 1.0 + randf_range(-pitch_var, pitch_var)
		p.play()


## Detiene todos los sonidos (al terminar o salir de la ronda).
func stop_all() -> void:
	stop_music()
	for p in _players:
		p.stop()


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


func _create_audio_player(player_name: String, bus_name: String) -> AudioStreamPlayer:
	var player := AudioStreamPlayer.new()
	player.name = player_name
	player.bus = bus_name
	add_child(player)
	return player


func _exit_tree() -> void:
	stop_all()
	if _created_audio_bus:
		var bus_index := AudioServer.get_bus_index(AUDIO_BUS)
		if bus_index >= 0:
			AudioServer.remove_bus(bus_index)
		_created_audio_bus = false
