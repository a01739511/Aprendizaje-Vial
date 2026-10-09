# Pantallas, recorridos y estado

## Destinos y overlays

| Destino | Ruta y payload | Entrada observable | Salida observable | Dueño y estado inicial relevante |
| --- | --- | --- | --- | --- |
| `HOME` | `Standard(HOME)`, sin payload | Inicio/fin de intro o `popToRoot` | Individual, multijugador o INFO | `MainActivity`; overlay `NONE`, `homeVisible` y música habilitada |
| `INDIVIDUAL_MAP` | `Standard(INDIVIDUAL_MAP)`, sin payload de ruta | HOME → Individual | Back o gameplay individual | pantalla de mapa; viewport y popup locales, progreso en `AppExecutionState` |
| `MULTIPLAYER_SETUP` | `Standard(MULTIPLAYER_SETUP)`, sin payload de ruta | HOME → Multiplayer | Back o `MINIGAMES` | `MainActivity`; 2 jugadores, sin equipos, 2 rondas disponibles por catálogo |
| `MINIGAMES` | `Standard(MINIGAMES)`, sin payload de ruta | Siguiente desde setup | Back o iniciar copa | `MainActivity`; selección de `gameId` |
| `GAMEPLAY` | `AppRoute.Gameplay(GameLaunchContext)` | lugar/nivel válido o ronda de copa | resultado, cancelación o salida temporal | contexto tipado; host de juego lazy |
| `STORE` | `Standard(STORE)`, sin payload | Sin entrada visible desde HOME; sólo lanzamiento diagnóstico/de prueba | Back | catálogo warmup y audio |

INFO y LOGIN son `AppOverlay`, no destinos. INFO tiene entrada visible en HOME;
LOGIN no tiene disparador visible en la composición de producción. La llamada
de `AppScreenHost` compone `AprendizajeVialHome(showSideUtilities = false)`, por
lo que quedan ocultos los botones laterales TIENDA y GUARDAR. El destino STORE
y el overlay LOGIN siguen implementados, pero no son rutas iniciadas por una
acción visible del usuario en el recorrido normal actual. La capa de fondo se
conserva fuera del subtree del destino; gameplay sólo cambia el contenido de
su destino.

`AppScreenHost` entra al destino con un fade-in de 220 ms, sin fade-out ni
recreación de la capa de fondo compartida. Los overlays y popups usan sus
propias animaciones en sus componentes.

## Inicio e intro

La Activity compone HOME antes de mostrar la intro para preparar el primer
destino. El canvas vectorial se presenta encima, conserva 16:9 y bloquea toques
hasta completar su timeline. Después del frame blanco final, el callback hace
visible HOME y arranca la sesión de audio. La prueba de autoplay verifica que
el callback ocurra una sola vez; la prueba de input verifica que un toque no
active el HOME transparente. Los perfiles de animación y límites audiovisuales
están en [audio-animation-controls.md](audio-animation-controls.md).

## Mapa individual

El flujo observable es:

```mermaid
sequenceDiagram
    participant U as Usuario
    participant M as IndividualMapScreen
    participant P as IndividualPlaceProgression
    participant N as AppNavigator
    participant H as AndroidGameplayHost
    participant G as GodotGameHost

    U->>M: abre mapa
    M-->>U: shell y estado de carga
    M-->>U: mapa, marcadores y viewport
    U->>M: toca lugar válido
    M->>P: consulta estado por placeId
    P-->>M: niveles y máximo completado
    M-->>U: muestra popup de niveles
    U->>M: elige nivel seleccionable
    M->>N: navega con AppRoute.Gameplay
    N->>H: compone el destino GAMEPLAY
    H->>G: inicia GameLaunchContext
    G-->>H: COMPLETED/CANCELLED/ERROR
    H->>N: aplica la política de retorno
    N-->>M: vuelve al mapa en flujo individual
```

El mapa expone únicamente `SHELL`, `CONTENT_LOADING` y `CONTENT_READY` mediante
`IndividualMapPresentationState`; no tiene un estado `FAILED`. En el renderer
ilustrado el contenido queda listo cuando overview, frame, viewport, todos los
tiles visibles y reveal terminan. Un tile visible fallido no completa ese
criterio, así que la presentación puede permanecer en `CONTENT_LOADING` aunque
el overview y el frame sigan visibles. Los otros modos cargan frame y roads por
`IndividualMapLayerLoader`.

## Lugares y niveles

`IndividualPlaceManifest.default()` contiene los dos lugares interactivos
`G2` y `G9`. Cada lugar tiene cinco niveles y un `gameId` estable:

| Lugar | Nombre actual | `gameId` | Bounds `x,y,width,height` |
| --- | --- | --- | --- |
| `G2` (punto 1) | `ESCUELA` | `cruza-calle` | `2413,8285,512,512` |
| `G9` (punto 2) | `Escuela de manejo` | `puntos-calma` | `9388,2412,512,512` |

Los dos lugares se pueden jugar desde el inicio. Cada uno mantiene su propio
progreso: su nivel 1 está disponible desde el inicio y completar un nivel
habilita el siguiente de esa misma construcción. Los IDs se conservan al mover
las parcelas para que el progreso de cada punto permanezca asociado al mismo
juego. El progreso de `G2` no condiciona ni cambia el de `G9`. Los slots
decorativos `L##` no están en el manifest y no abren popup.

Un resultado sólo aumenta progreso cuando es `COMPLETED`, coincide en sesión y
`gameId`, contiene un contexto individual válido, y su `placeId` y nivel
pertenecen al lugar. El máximo es monótono. En producción,
`AppExecutionState` crea el `InMemoryIndividualProgressStore` y conserva
`IndividualPlaceProgression` durante las recreaciones de Activity. Un proceso
nuevo crea otro ViewModel con el progreso vacío.

## Contrato de resultado individual

`IndividualPlaceProgression.acceptResult` sólo acepta un resultado
`COMPLETED` cuyo `sessionId` y `gameId` coincidan con `GameLaunchContext`,
cuyo `contractVersion` sea `CONTRACT_VERSION` y cuyo contexto individual
corresponda al `placeId`, nivel y dificultad registrados en el manifest.
`CANCELLED`, `ERROR`, sesión o juego ajenos, lugar desconocido, dificultad
inválida y niveles omitidos no avanzan el progreso.

El máximo es monótono e independiente por lugar. Sólo el siguiente nivel de
cada construcción y los niveles ya completados son seleccionables; un slot
desconocido no crea popup ni ruta.

## Copa multijugador

`MultiplayerSetupConfiguration` publica 2, 3 o 4 jugadores, modo `NO_TEAMS` o
`TEAMS`, y rondas de catálogo suficientes. Los puntos configurados por defecto
son 1, 3 y 5; si el catálogo disponible queda por debajo del siguiente punto,
se ofrecen los conteos intermedios hasta su tamaño (con los dos juegos actuales:
1 y 2). `CupFlowController.start` exige la cantidad exacta de `roundGameIds`,
IDs no vacíos y sin repetición. La selección por catálogo usa
`CupRoundSelector.selectGameIds`: el mismo seed produce el mismo orden, cada
`gameId` aparece una sola vez y el catálogo debe contener suficientes juegos.

La copa comienza en `GAMEPLAY` con la primera ronda. `CupSession` acepta un
resultado terminal sólo cuando coinciden la sesión y el `gameId` de la ronda
activa; también rechaza IDs de puntuación que no pertenezcan al roster. Un
resultado duplicado, ajeno, de otra ronda o tardío no avanza la secuencia.

Un `COMPLETED` válido avanza directamente a la ronda siguiente. Al aceptar el
resultado de la última ronda, la copa termina y la app vuelve a
`MULTIPLAYER_SETUP`. Android no acumula el marcador ni presenta pantallas
intermedias o finales de la copa en este checkpoint. El host del minijuego es
el dueño de las presentaciones del juego; los resultados de protocolo siguen
transportando puntos por partida.

`CupFlowController.cancel` y un `CANCELLED` de la ronda activa dejan la fase
`CANCELLED` y rechazan callbacks posteriores. Una cancelación de una ronda
anterior o posterior a la última se rechaza. Back/Escape durante gameplay
cancela la copa y vuelve a `HOME`. El botón temporal de salida del gameplay
multijugador cancela la copa y vuelve a `MULTIPLAYER_SETUP`. Una ejecución
nueva crea una copa vacía; una recreación normal conserva el controlador en
`AppExecutionState`.

## Audio y restauracion

`AudioSessionController` pertenece a `AppExecutionState`. `MainActivity` lo
pausa en `onPause` y lo reanuda en `onResume`; al recrear Activity conserva el
mismo controlador, posición de pista y toggle. `AppExecutionState.onCleared()`
lo cierra cuando termina la ejecución. El `AndroidSessionAudioOutput` conserva
`applicationContext`, no una Activity. Una ejecución nueva crea controlador,
playlist y toggle con sus valores iniciales, sin almacenamiento externo.

`GodotGameHostProcess` mantiene el mismo bridge, plugin y superficie durante
la recreación de Activity. Antes del nuevo contenido, `MainActivity` reancla
ese bridge a la Activity nueva y Godot vuelve a enlazar el mismo contenedor de
render. El `GodotGameHost` conserva la sesión y reconoce el mismo `sessionId`
sin enviar otro `START`. La composición nueva registra su callback; resultados
que lleguen durante el intervalo se entregan al reanudar.

Cuando la Activity termina, el host cancela una vez la sesión sin aplicar sus
resultados, quita la referencia a la Activity y deja el engine de proceso sin
sesión. Si Android crea otra Activity dentro del mismo proceso, reutiliza ese
host y una partida nueva recibe otro `sessionId`. La implementación está
cubierta por pruebas JVM e instrumentadas; la prueba instrumentada de
recreación aún requiere ejecución en un dispositivo conectado.

La música reproduce en HOME, setup multijugador, selector de minijuegos, tienda
y mapa individual. Se mantiene detenida antes de terminar la intro y durante
gameplay individual o multijugador. La pausa de Activity guarda la posición y
`onResume` retoma el track. El catálogo, la regla de SFX y sus límites
probatorios están en [audio-animation-controls.md](audio-animation-controls.md).

## Back, Escape y payload de rutas

`MainActivity` activa `BackHandler` cuando existe un destino anidado o un
overlay. Back/Escape cierra INFO o LOGIN primero; una copa activa se cancela y
vuelve a HOME; los demás destinos consumen el back stack. HOME sin overlay deja
el handler desactivado para que el sistema cierre la Activity.

`Gameplay` usa `AppRoute` con payload tipado. `replaceCurrent` conserva el
payload de la ruta solicitada incluso cuando la entrada previa del back stack
comparte destino; avanzar a la siguiente ronda no crea una entrada adicional.

## Fuentes y pruebas

- [AppDestination.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/navigation/AppDestination.kt)
- [IndividualMapScreen.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/ui/home/IndividualMapScreen.kt)
- [IndividualPlacePopup.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/ui/home/IndividualPlacePopup.kt)
- [IndividualPlaceManifest.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/places/IndividualPlaceManifest.kt)
- [IndividualPlaceProgression.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/places/IndividualPlaceProgression.kt)
- [IndividualProgress.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/progress/IndividualProgress.kt)
- [C1NavigationIntegrationTest.kt](../app/src/androidTest/java/mx/tec/a01739511/aprendizajevial/ui/home/C1NavigationIntegrationTest.kt)
- [C4MapInteractionIntegrationTest.kt](../app/src/androidTest/java/mx/tec/a01739511/aprendizajevial/ui/home/C4MapInteractionIntegrationTest.kt)
- [IndividualPlacePopupContractTest.kt](../app/src/androidTest/java/mx/tec/a01739511/aprendizajevial/ui/home/IndividualPlacePopupContractTest.kt)
- [IndividualPlaceProgressionTest.kt](../app/src/test/java/mx/tec/a01739511/aprendizajevial/core/places/IndividualPlaceProgressionTest.kt)
