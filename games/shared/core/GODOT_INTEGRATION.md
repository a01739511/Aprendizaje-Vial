# Contrato Android ↔ Godot (PS-03)

Android mantiene la autoridad sobre navegación, ciclo de sesión y orden
seleccionado de la copa. Envía la lista completa una vez. El adaptador Godot
construye un ActivityConfig y el ActivityHost del marco ejecuta las rondas,
acumula puntos, muestra recapitulaciones y presenta el podio.

## Mensajes

Todos los mensajes usan `protocol_version=1` y estos campos comunes:

```text
protocol_version, type, session_id, game_id
```

`START` agrega `level`, `difficulty`, `flow`, `mode`, `place_id`,
`current_round`, `total_rounds`, `seed`, `active_players` y
`round_game_ids`. Para una copa, `round_game_ids` conserva exactamente el orden
elegido por Android y `game_id` es su primer elemento. Godot emite exactamente
un resultado terminal:

- `COMPLETED` de copa con `completed_game_ids`, marcador final `points` y `podium`.
- `COMPLETED` individual con `passed`.
- `CANCELLED` sin puntos.
- `ERROR` con `error_message` y sin navegación.

El host Android valida versión, sesión, `gameId`, orden completo, destinatarios
del marcador y coherencia del podio, y entrega el resultado a
`GameResultDelivery`. Duplicados, mensajes de otra sesión y callbacks tardíos
después de cancelación se descartan.

## Host único y carga perezosa

`GameHost` es la única raíz Godot y el adaptador directo del plugin Android. Su
registro contiene rutas como strings; resuelve las escenas al recibir
`start_game()`. El `ActivityHost` compartido conserva el orden recibido,
reemplaza la escena por ronda y administra marcador, recapitulaciones, podio,
resultado individual y cancelación. Android solo recibe el cierre final.

## Importar otro paquete

El paquete debe contener `minigame.json`, una escena con un único
`MinigameConnector`, scripts y assets. El conector recibe el contexto del
marco y entrega un resultado tipado por ronda.

```powershell
.\games\shared\core\import_godot_minigame.ps1 `
  -PackagePath .\ruta\al\paquete
```

El importador valida e instala la escena y los assets en el proyecto Godot,
actualiza el catálogo compartido que consumen Godot y Android, y copia la
portada al asset catalog de Android. La lista de selección y el registro de
escenas se obtienen de ese catálogo. El manifest declara los flujos, el rango de
jugadores, si el juego acepta equipos y los bordes de los controles compartidos:
`audio_toggle_edge` acepta `TOP`, `RIGHT`, `BOTTOM` o `LEFT`, y
`status_hud_edge` acepta `TOP` o `BOTTOM`. También puede declarar vidas y timer
(`uses_lives`, `starting_lives`, `uses_timer` y `timer_duration_seconds`), recursos
que el Host comparte con la escena. Android ajusta el selector a las capacidades
del juego y ambos hosts rechazan configuraciones no compatibles. Los
desarrolladores no editan Kotlin ni `scripts/game_host.gd` al incorporar cada
minijuego.

Después de importar, ejecuta
`games/shared/core/build_godot_pack.ps1` y compila Android. Para reimportar un
ID existente usa `-UpdateExisting`.

## Juegos en el paquete actual

`memorama` carga su escena desde el paquete importado. `puntos-calma` carga La
Ciudad Paciente en la Escuela de Manejo y `cruza-calle` carga Cruza La Calle
en G2 (ESCUELA); cada minijuego individual tiene cinco niveles. Ambos usan sus
escenas propias. `carrera-reacciones` conserva `Tracer.tscn`.

La Ciudad Paciente reproduce música durante la ronda y tres efectos: frenado,
aparición y deslizamiento de distracciones. El control compartido de audio
silencia todos los reproductores desde `Master`.

Cruza La Calle usa las tres vidas compartidas del HUD, lo ubica arriba desde el
inicio y no tiene temporizador.
Cada nivel multiplica por cuatro sus tramos: el recorrido tiene 16, 24, 28, 36
y 40 cruces en total; 0, 0, 4, 8 y 12 son carreteras rápidas con semáforo. Aumentan la
densidad de tráfico, la proporción de camiones y taxis, y la probabilidad de
obstáculos en pasto (18–36 %) y banquetas normales (8–22 %). La anchura media de
carril aumenta con la dificultad para elevar la presión de tráfico sin eliminar
los cruces anchos en niveles altos. El PCK Android actualizado mide 36,247,792
bytes y su SHA-256 es
`14a10b78a3575d1f8690af04b3b9c7eea34a271c29550365cb21483c9e462564`.

## Trazador

`scenes/Tracer.tscn` es una escena `Node2D` mínima. Tras `START`, una entrada
de toque, mouse o espacio emite `COMPLETED` una sola vez. La configuración usa
resolución lógica `2560×1600`, expansión horizontal y una zona segura
horizontal; no existe mundo ni cámara 3D.

## Toolchain, empaquetado y límites

El proyecto está fijado a Godot `4.7.2-stable`, Standard Windows x86_64,
GDScript y renderer Mobile. La instalación reproducible usa el ejecutable
oficial autocontenido:

```text
C:\Users\Giorgio\AppData\Local\Programs\Godot\4.7.2\Godot_v4.7.2-stable_win64_console.exe
```

La versión se valida con `--headless --version` antes de generar el paquete.
Android resuelve la biblioteca oficial `org.godotengine:godot:4.7.2.stable`
desde Maven Central. `GodotAndroidEngineBridge` usa una sola instancia por
proceso, inicializa el motor únicamente al entrar a `GAMEPLAY`, monta el
`main-pack` y conserva el lifecycle de la `ComponentActivity` existente.

El PCK con el marco compartido y los recursos importados se genera con:

```powershell
.\games\shared\core\build_godot_pack.ps1
```

El resultado queda en
`android/app/src/main/assets/godot/la-ciudad-paciente.pck`. Ese prefijo es
independiente de `android/app/src/main/assets/individual-map`, que contiene el
bundle del mapa y no debe copiarse, limpiarse ni mezclarse con el paquete de
gameplay. La exportación no incluye las fuentes de pruebas ni archivos
temporales; conserva los recursos importados y transformados que Godot necesita
para cargar las escenas y texturas en ejecución.

La integración permite únicamente escenas 2D y 2.5D ligera: Node2D,
CanvasItem, capas/parallax y shaders 2D pequeños. No se permiten Node3D,
Camera3D, físicas 3D, modelos, iluminación 3D, partículas masivas ni texturas
pesadas sin una decisión explícita posterior. Cada minijuego es propietario de
su música y efectos de sonido: crea y detiene sus reproductores y recursos al
terminar o salir de la ronda. El marco no reproduce contenido de audio; su único
control de audio compartido silencia y reactiva el bus `Master`.

## Auditoría final PS-10

Los recorridos conservan la secuencia mapa → popup → nivel → `GAMEPLAY` →
resultado individual → regreso al mapa, y configuración → selector con orden
de copa → `GAMEPLAY` → recapitulaciones Godot → podio → `HOME`. Android decide
la selección y el destino. El `ActivityHost` compartido decide el avance entre
las escenas Godot y Android recibe un único resultado terminal.

El controlador nativo de sesión gobierna la playlist/SFX de la interfaz Android
y su lifecycle; `AppScreenHost` aplica un único fade-in de 220 ms al contenido
del destino, dejando `AppBackgroundLayer`, warmup, cachés y scheduler fuera de
la animación. Dentro del juego, cada minijuego controla su propio audio; el
marco solo ofrece el mute compartido. El popup informativo usa el enlace
canónico, fallback visible y controles redondeados centralizados.

La verificación final usa exactamente Godot
`4.7.2.stable.official.ed1daf0bf`, Standard Windows x86_64, GDScript, renderer
Mobile y el PCK separado. El paquete no incluye `individual-map`; ese bundle
se conserva intacto y las escenas siguen limitadas a 2D/2.5D ligera.
