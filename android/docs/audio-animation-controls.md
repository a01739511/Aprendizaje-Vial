# Audio, animación y controles

## Entrada de la aplicación

`MainActivity` prepara el destino HOME antes de iniciar `FundacionAdoIntroCanvas`.
La intro ocupa el viewport, mantiene un viewbox 1920 × 1080 y escala el arte
completo. Su reproducción predeterminada dura 1.680 ms; después espera otro
frame para presentar el lienzo blanco final y llama `onFinished` una vez por
ciclo del efecto. La Activity hace visible HOME y arranca la sesión de audio
desde ese callback.

Mientras el lienzo está montado, su `pointerInput` consume los toques sobre
toda la pantalla. Esto impide que un control de HOME, ya compuesto detrás y
transparente, navegue antes de la entrada. Las pruebas cubren el aislamiento de
toque y la finalización única del autoplay.

La reproducción del intro no consulta `AnimationProfile`; el fade intro–HOME de
420 ms también usa duración fija. Por decisión del director, ambas animaciones
conservan ese comportamiento. El fondo ambiental de HOME sí recibe el perfil:
queda estático en `OFF` y mantiene su ciclo actual en `FULL` y `REDUCED`. La
revisión física comprobará el estado estático.

## Catálogo audiovisual de Android

| Recurso | Uso configurado | Metadatos observables | Procedencia/licencia en Android |
| --- | --- | --- | --- |
| `app/src/main/res/raw/stroll_through_the_grand_plaza.mp3` | Pista de playlist; ID `stroll_through_the_grand_plaza` | MP3, 60,024 s, 1.415.326 bytes; el tag ID3 declara el título `Stroll Through the Grand Plaza`; SHA-256 `158574374945851E811A83529530BA74E131B19B6DA270B56AC0B12675D1BFDC` | No consta autor, proveedor, licencia ni archivo fuente en el árbol Android revisado. |
| `app/src/main/res/raw/button_press.wav` | El catálogo asigna este mismo sample a cada `AudioSfx` | WAV, 0,439 s, 77.518 bytes; SHA-256 `9686CEA1F6574842217A7433CB08AFD9E46D8F7FEC7D0E87595D6FEE4A8C6A12` | No consta autor, proveedor, licencia ni archivo fuente en el árbol Android revisado. |

La app usa una pista musical y un sample compartido para `NAVIGATE`, `BACK`,
`CONFIRM`, `START`, `TOGGLE`, `CANCEL` y `RESULT`. Aunque el enum distingue
tipos semánticos, el cableado de producción envía `CONFIRM` desde el
CompositionLocal y el catálogo también resuelve todos los tipos al mismo WAV.
`SoundPool` carga una sola copia por recurso y mezcla hasta 16 reproducciones
cortas simultáneas; los toques no crean ni liberan reproductores individuales.
No hay evidencia de samples separados por acción.

Las pruebas con `AudioSessionController` usan un output grabador; demuestran la
política del controlador, no la calidad perceptual, mezcla, volumen real,
latencia, interrupciones de audio ni compatibilidad de `SoundPool` en hardware.
La procedencia y los derechos de estos dos recursos siguen pendientes.

## Política de la sesión musical

`AppExecutionState` crea un `AudioSessionController` para la ejecución. La
raíz convierte la ruta visible al destino de audio con `audioDestinationFor`;
la función vive en `core/audio/AppAudioDestination.kt` y conserva el fallback
individual cuando GAMEPLAY no trae una ruta typed `Gameplay`. La playlist usa
seed `0L`, tiene actualmente una sola pista y reproduce en loop al
finalizar cada track. El controller inicia con destino `INTRO`, sesión aún no
iniciada y toggle musical encendido.

| Destino | Música |
| --- | --- |
| `HOME`, `MULTIPLAYER_SETUP`, `MINIGAMES`, `STORE`, `INDIVIDUAL_MAP` | Reproduce si la Activity está resumed, el intro ya terminó y el toggle está encendido. |
| `INTRO`, `INDIVIDUAL_GAMEPLAY`, `CUP_GAMEPLAY` | Detenida o todavía no iniciada. |

`MainActivity.onPause()` captura posición y pausa. `onResume()` reanuda el mismo
track desde esa posición si la salida puede conservar el reproductor; de lo
contrario reinicia desde el offset guardado. El controller sobrevive a una
recreación normal de Activity dentro de su ViewModel y se libera al limpiar el
ViewModel. `AndroidSessionAudioOutput` conserva `applicationContext`; recurso
ausente o error al crear `MediaPlayer` produce silencio controlado.

Los SFX sólo se emiten después del intro, con Activity resumed y música
habilitada. Por contrato actual, silenciar música también silencia los SFX.
El mute anima volumen sin pausar ni reiniciar la pista: dura 300 ms en perfil
`FULL` y 150 ms en `REDUCED`. El trazo del botón sigue el progreso normalizado;
la ganancia musical usa una curva coseno suave para evitar cambios bruscos en
los extremos.

## Perfil de movimiento

`AnimationProfileResolver` produce `OFF` si se pide reducir movimiento o la
escala del animador es cero; produce `REDUCED` en modo ahorro de energía; de lo
contrario `FULL`. `AnimationProfileProvider.rememberCurrent` relee señales del
sistema cada 250 ms.

El perfil se usa en transiciones de destino, reentrada de HOME, mapa, popup de
lugar, popup/utilidades, selección/setup multijugador, guía de selección, mute
musical y fondo ambiental de HOME. En este último, `OFF` fija la fase en cero y
evita crear el ciclo infinito; `FULL` y `REDUCED` conservan el ciclo actual.
La intro y el fade de entrada a HOME mantienen sus tiempos fijos por decisión
del director. Al clonar, se conserva esta diferencia y se respeta la política
de movimiento de cada control y superficie que sí consulta el perfil.

Pruebas principales: `AnimationProfileTest`, `MusicMuteLineAnimationTest`,
`HomeCornerReentryAnimationTest`, `InfoPopupAnimationTest`,
`FundacionAdoIntroInputTest` y pruebas de movimiento de HOME/setup/mapa.

## Contratos de controles compartidos

`MainActivity` instala `LocalInteractiveButtonSound`, que llama
`audioController.playSfx(CONFIRM)`. `Modifier.interactiveClickable` y
`interactiveButtonAction` invocan el sonido una vez antes de ejecutar la acción
una vez. Un control deshabilitado no dispara ni sonido ni acción. Los botones
HOME, vuelta atrás, selección del mapa, setup, gameplay y overlays
usan una de estas rutas o un helper que las envuelve.

INFO es una acción distinta: `FundacionAdoInfoContract` intenta abrir
`https://www.fundacionado.org/` con `ACTION_VIEW`; si no hay navegador o se
rechaza el intent, conserva y muestra un mensaje de fallback. Sus pruebas
unitarias cubren destino y fallback; pruebas instrumentadas comprueban la
presencia del enlace y del cierre.

La producción oculta los atajos laterales de TIENDA y GUARDAR desde HOME. STORE
y LOGIN permanecen implementados, pero no tienen entrada normal visible; su
presencia en el host no demuestra que un cliente pueda alcanzarlos. Véase
[screens-flows.md](screens-flows.md#destinos-y-overlays).

Pruebas de contrato: `InteractiveButtonSoundContractTest` (incluye abrir,
cancelar y guardar nombres de jugadores),
`AppAudioDestinationMappingTest`, `AudioSessionControllerTest`,
`C6ActivityLifecycleIntegrationTest`,
`C6ApplicationSurfaceIntegrationTest`, `IndividualPlacePopupContractTest`,
`FundacionAdoInfoContractTest` y `FundacionAdoInfoResponsiveTest`.
