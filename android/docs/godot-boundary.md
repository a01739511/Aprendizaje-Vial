# Límite Android–Godot

Esta página registra el contrato Android actual, el SDK Godot 4.7.2 y el
adaptador del Framework Godot que se empaqueta en Android.

## Carga y transición actual

La intro nativa termina antes de ampliar la superficie Godot. La portada final
permanece visible hasta que la escena de la sesión confirma un fotograma;
los errores y resultados terminales también liberan la transición. No se muestra
una pantalla de estado mientras se prepara el juego. Godot solicita en segundo
plano únicamente la escena de la primera ronda. Al terminar una ronda libera
su escena y carga la siguiente durante la transición desde la recapitulación.
El host no conserva una caché de escenas entre partidas.

El PCK compartido actual tiene SHA-256
`c3d79519cfd448fe15ba841c431bd48140136a7d171de23654aee23b67ae6078`.

## Tamaños por dispositivo

Android identifica teléfonos por `smallestScreenWidthDp < 600` y envía esa
clasificación al host. En teléfonos, casa y bocina crecen un 55 %, el indicador
de vidas o tiempo hasta un 80 % y las tarjetas y sus nombres hasta un 55 %.
El tamaño del indicador se limita cuando necesita compartir un borde con otros
controles. En tabletas se conservan las medidas existentes. iOS utiliza la
clasificación de teléfono o iPad del sistema para el mismo contrato.

## Responsabilidades

Android conserva navegación, selección del orden de copa, jugadores, contexto,
sesión, cancelación, validación final y siguiente destino. Godot recibe el
orden completo y su GameHost crea un ActivityConfig para el ActivityHost
compartido. Ese Host controla las rondas, marcador, recapitulaciones y podio.
GodotGameHostProcess evita crear un segundo motor lógico en el mismo proceso;
GodotGameHost recibe un solo resultado terminal.

El bridge se prepara durante la intro nativa, después de que ésta haya dibujado
su primer fotograma. Una sola vista Godot permanece montada en un rectángulo de
1 dp fuera del área visible y táctil mientras Android presenta sus pantallas;
así el bucle del motor queda inicializado antes de tocar Jugar. Al entrar a
`GAMEPLAY`, esa misma vista ocupa la pantalla. La
inicialización también revierte los efectos de ventana que el SDK Godot aplica
al crearla: no deja activada la pantalla y no conserva un callback global de
animación del teclado en la ventana de Android. El splash de Godot está
desactivado. Al pulsar Jugar, la intro nativa se reproduce antes de ampliar la
superficie de Godot. Su último fotograma permanece como cubierta hasta que
`gameplayReady(session_id)` confirma que la primera escena se ha montado y
renderizado. La cubierta también se retira ante un error o resultado terminal.
Los perfiles de animación reducida o desactivada conservan la misma espera de
preparación, sin mostrar una pantalla de carga.

`Godot.initEngine()` ejecuta inicialización nativa síncrona en un worker de
prioridad de fondo. El registro de escenas se carga al conectar el plugin,
y las escenas de minijuegos se solicitan mediante el cargador de recursos en
segundo plano. Solo se solicita la primera escena al iniciar la sesión; durante
una copa, la escena anterior se libera y se solicita la siguiente después de
la recapitulación. El mismo motor se reutiliza entre partidas. Los errores de
carga y los inicios que exceden el límite de tiempo siguen la ruta de error.

El plugin expone `getAudioEnabled()` para que GameHost consulte el estado nativo
al conectar y antes de cada `START`; los cambios durante la partida llegan por
`audio_enabled_changed`. Así el control compartido refleja la última preferencia
aunque la pantalla se haya alternado antes de iniciar Godot.

La navegación Atrás pertenece a Android. `config/quit_on_go_back=false` evita
que Godot cierre su bucle interno cuando la Activity recibe ese evento; de lo
contrario, el engine persistente quedaría marcado como listo aunque ya no
pudiera aceptar otro `START`.

## Protocolo observable

`GODOT_CONTRACT_VERSION` es `1`. Android → Godot usa el signal
`start_game` con:

- `protocol_version`, `type=START`, `session_id`, `game_id`;
- `flow`, `mode`, `place_id`, `level`, `difficulty`;
- `current_round`, `total_rounds`, `seed`, `active_players` y
  `round_game_ids` cuando es una copa.

Godot → Android entra por el método `publishResult`. El payload debe contener
`protocol_version`, `type`, `session_id`, `game_id` y `points`. Una copa
completada añade `completed_game_ids` y `podium`; un nivel individual añade
`passed`. `ERROR` requiere `error_message`. Los estados terminales son
`COMPLETED`, `CANCELLED` y `ERROR`.

El adaptador convierte las listas del payload en arreglos Java `Object[]` y los
mapas en `org.godotengine.godot.Dictionary`. El JNI de Godot convierte
recursivamente esos arreglos a `Array` de GDScript; `java.util.List` se conserva
como objeto Java y no satisface la validación del contrato.

El bridge ignora payloads mal formados. El host además rechaza versión
incorrecta, sesión o juego ajenos, orden de copa incompleto, destinatarios
inesperados, podios incoherentes, duplicados, mensajes después de cancelación y
callbacks tardíos. `CANCELLED` no lleva puntos; `ERROR` requiere mensaje.


La compilación usa Godot 4.7.2. La medición anterior al cambio de carga bajo
demanda registró `hostReady()` a los 8.5 y 12.2 segundos en dos arranques fríos
del emulador Android x86_64 (2560×1600); el selector mostró `PREPARANDO` durante
0.6 y 4.2 segundos en dos rutas rápidas a Memorama. Ese resultado pertenece al
precargado global anterior y no valida el handshake actual. La comprobación del
arranque y de `gameplayReady(session_id)` con carga bajo demanda queda pendiente
de la revisión de esta corrección.

## Lifecycle Android

`GodotGameHostProcess` es dueño de un único `GodotGameHost`, bridge, plugin y
contenedor de render durante la vida del proceso. El bridge usa
`applicationContext` para el contenedor y mantiene una referencia mutable a la
Activity actual.

La Activity declara `orientation|screenSize|smallestScreenSize|screenLayout`
en `configChanges`; `MainActivity.onConfigurationChanged()` pasa el cambio al
engine. Al destruirse una Activity, el bridge pausa Godot y desprende el
contenedor de su parent, pero no llama `Godot.onDestroy()`: esa llamada termina
el render thread y no permite reutilizar el singleton nativo en el mismo
proceso. La Activity siguiente enlaza su referencia al mismo bridge y vuelve a
llamar `onInitRenderView`; Godot devuelve el contenedor que ya creó, que se
reanuda al recibir `onStart` y `onResume`. Así se conservan plugin, router y
superficie. La sesión se cancela sólo cuando la Activity termina una ejecución;
una recreación por configuración la conserva.

Los resultados recibidos mientras la Activity no está reanudada se encolan.
La nueva composición registra su listener y el host los entrega una sola vez
al reanudar. La salida de `GAMEPLAY` libera la sesión; una cancelación explícita
usa `cancel()` y emite un único `CANCELLED`.

Cuando la Activity termina, Android invalida la entrega, cancela una vez la
sesión activa, limpia resultados pendientes y desconecta la Activity. El host
de proceso permanece sin sesión para reutilizar el singleton Godot si Android
crea otra Activity antes de matar el proceso. Una ejecución nueva obtiene un
`AppExecutionState` y valores de app nuevos. La muerte del proceso descarta
también el engine singleton. La API `close()` queda para cierre explícito del
host; `MainActivity.onDestroy()` no la usa.

El proyecto contiene pruebas JVM e instrumentadas para el lifecycle y el
contrato de la integración. La suite JVM y `:app:assembleDebug` pasan con el
precalentamiento en intro y el splash desactivado. La recreación de Activity y
el reanclaje del SDK Godot real requieren una comprobación instrumentada.

## Catálogo de paquetes y escenas

Android carga `assets/godot/minigames/catalog.json` para poblar el selector,
resolver las portadas importadas y construir `GodotGameRegistry`. GameHost
carga el catálogo equivalente desde `res://minigames/catalog.json` dentro del
PCK. El importador mantiene las copias alineadas y agrega la ruta de escena a
ambos lados. El manifest declara los flujos habilitados, rango de jugadores y
compatibilidad con equipos. Android adapta sus opciones a esas capacidades y
valida cada juego antes de inicializar Godot; GameHost repite la validación
antes de abrir ActivityHost. Resolver el registro no instancia escenas.

Memorama carga su escena real desde `res://minigames/memorama/scenes/Main.tscn`.
La Ciudad Paciente (`puntos-calma`) carga
`res://minigames/puntos-calma/scenes/Main.tscn`; Cruza La Calle
(`cruza-calle`, lugar G2 ESCUELA) carga
`res://minigames/cruza-calle/scenes/Main.tscn`. Ambos minijuegos individuales
ofrecen cinco niveles. Carrera de Reacciones conserva `Tracer.tscn` como escena
temporal. Cada START de copa incluye la lista seleccionada completa y GameHost
crea en ese orden las definiciones que consume ActivityHost.
Android muestra directamente la superficie Godot y conserva la navegación.

## Integración con el Framework Godot

El paquete fuente es Godot Framework 1.4.0-alpha.35. Se instala como add-on
completo en el proyecto Godot empaquetado. Su ActivityHost conserva marcador,
recapitulaciones y podio; cada escena recibe level, difficulty, seed, place_id,
jugadores y destinatarios por RoundContext.

El adaptador convierte las esquinas y equipos de Android a asientos explícitos
del marco, conserva los IDs de jugadores y traduce TEAM_LEFT/TEAM_RIGHT a los
IDs de plataforma left/right. En cada ronda, MinigameConnector acepta un
resultado completo tipado. Android valida el orden completo, que puntos y
podio coincidan y que las filas incluyan todos los destinatarios.

## Incorporación de juegos

`games/shared/core/import_godot_minigame.ps1` instala un paquete validado,
actualiza el catálogo canónico, las copias para Godot y Android, y su portada
Android. El selector Android y ambos registros de escenas leen ese catálogo.
Un paquete nuevo no requiere modificar código Kotlin ni `game_host.gd`.

Las partidas individuales devuelven passed y Android solo registra el avance
si el nivel fue aprobado. La política de cancelación sigue compartida:
cancelación desde Android invalida inmediatamente la entrega y la señal de
Godot se descarta si llega después.

## PCK empaquetado

El host informa un frame renderizado por segundo al bridge Android mientras
la app está activa. Si el renderer deja de responder después de reanudar la
app, o Godot solicita reiniciar, el bridge recrea el proceso para iniciar un
runtime limpio y evitar una superficie negra. iOS conserva su ciclo de vida
nativo de Godot; el reporte compartido del PCK no llama a ningún plugin Android
en esa plataforma.

El bridge declara `--main-pack res://godot/la-ciudad-paciente.pck` y
`--disable_godot_splash`. El proyecto también desactiva la imagen del splash
interno. El script
`games/shared/core/build_godot_pack.ps1` exporta en una ruta de preparación,
valida la cabecera `GDPC` y después actualiza el asset consumido por Android.
El paquete incluye GameHost, Tracer, Memorama, Carrera de Reacciones,
La Ciudad Paciente, Cruza La Calle, el add-on 1.4.0-alpha.35 y sus escenas compartidas; excluye los recursos
bajo `tests/`.

El asset fuente incluido en Android es:

```text
app/src/main/assets/godot/la-ciudad-paciente.pck
```

El renderer está configurado en modo Compatibility para evitar la pérdida de
presentación Vulkan reproducida en el emulador. El PCK mide 41,310,860 bytes y
su SHA-256 es
`c3d79519cfd448fe15ba841c431bd48140136a7d171de23654aee23b67ae6078`.
El marco dibuja un contorno y una sombra oscura detrás de los íconos de casa y bocina, sin cambiar sus dimensiones ni sus tintes.
El recap comparte el fondo estampado del podio, amplía los personajes y centra
verticalmente los nombres en cada fila; el HUD de Puntos de calma muestra el
puntaje y el multiplicador desde valores numéricos tipados. La meta de Puntos de
calma se estima al inicio con los obstáculos esperados y una proporción de
acierto de 85 %, y permanece fija durante la partida. La Ciudad Paciente
reproduce música y tres efectos con el audio compartido habilitado. Cruza La Calle
reproduce en G2 la música proporcionada para el juego mediante el bus calibrado
y limitado del minijuego; sus siete SFX conservan sus niveles existentes. El
mute compartido sigue actuando sobre `Master`. Cruza La Calle configura arriba
el HUD de vidas del marco, tiene tres vidas, no usa temporizador y escala
la distancia a 16, 24, 28, 36 y 40 cruces en total, con 0, 0, 4, 8 y 12
carreteras rápidas. En sus cinco niveles aumentan la densidad de tráfico, los vehículos
pesados y los obstáculos de pasto y banqueta. La entrada del APK debe coincidir
en tamaño y SHA-256 con el asset
fuente; el PCK se empaqueta sin compresión.
`assets/minigames/covers/`.
El podio incluido usa nombres centrados verticalmente y tipografía reducida
para mostrar más longitud sin invadir el marco.

## Fuentes y pruebas

- [GodotGameContracts.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/gameplay/GodotGameContracts.kt)
- [GodotGameHost.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/gameplay/GodotGameHost.kt)
- [GodotAndroidEngineBridge.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/gameplay/GodotAndroidEngineBridge.kt)
- [GodotProtocolPlugin.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/gameplay/GodotProtocolPlugin.kt)
- [GodotGameplayHost.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/ui/home/GodotGameplayHost.kt)
- [GodotGameHostTest.kt](../app/src/test/java/mx/tec/a01739511/aprendizajevial/core/gameplay/GodotGameHostTest.kt)
- [GodotHostActivityLifecycleIntegrationTest.kt](../app/src/androidTest/java/mx/tec/a01739511/aprendizajevial/core/gameplay/GodotHostActivityLifecycleIntegrationTest.kt)
- [GodotGameplayHostContractTest.kt](../app/src/androidTest/java/mx/tec/a01739511/aprendizajevial/ui/home/GodotGameplayHostContractTest.kt)
