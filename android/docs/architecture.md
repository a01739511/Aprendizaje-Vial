# Arquitectura y contexto

## Clasificación de afirmaciones

| Etiqueta | Uso en esta documentación |
| --- | --- |
| **Producto** | Regla que debe conservar la experiencia y que no se deduce únicamente de una implementación. |
| **Actual** | Comportamiento observado en código, manifest, Gradle, asset o prueba. |
| **Técnica** | Límite o mecanismo elegido para implementar el comportamiento Android. |
| **Pendiente** | Conflicto, hueco de evidencia o decisión que no debe presentarse como cerrado. |

## Contexto

**Producto:** la presentación Android se define para una ventana horizontal. La
actividad actualmente permite redimensionar la ventana y usa
`sensorLandscape`; la experiencia esperada entre tamaños debe conservar sus
reglas y recorridos.

**Actual:** `MainActivity` crea la composición raíz, conserva el navegador
tipado, los ajustes de la sesión, el runtime compartido, el audio, el host de
Godot y el controlador de copa. `AppScreenHost` compone el destino actual, el
fondo compartido y los overlays.

**Técnica:** Android mantiene la autoridad sobre navegación, contexto de juego,
progreso individual y secuencia de rondas. Godot recibe un lanzamiento y
devuelve un resultado terminal por el límite descrito en
[godot-boundary.md](godot-boundary.md).

## Contenedores y responsabilidades

```mermaid
flowchart LR
    Activity["MainActivity<br/>lifecycle y estado raíz"]
    Nav["AppNavigator<br/>rutas tipadas"]
    Host["AppScreenHost<br/>destino y overlays"]
    Core["Core<br/>contratos, progreso, copa, audio"]
    Map["IndividualMapScreen<br/>mapa y lugares"]
    Godot["GodotGameHost<br/>sesión de gameplay"]
    PCK["Asset PCK<br/>la-ciudad-paciente.pck"]
    Assets["Assets Android<br/>mapa, UI y audio"]

    Activity --> Nav
    Activity --> Core
    Nav --> Host
    Host --> Map
    Host --> Godot
    Core --> Map
    Core --> Godot
    Godot --> PCK
    Map --> Assets
```

## Lifecycle y estado compartido

- `MainActivity.onCreate` obtiene el `AudioSessionController` de su
  `AppExecutionState` y crea el contenido Compose.
- `onStart`, `onResume`, `onPause` y `onStop` propagan lifecycle al host Godot y
  pausan o reanudan audio.
- `AppRuntime` contiene scheduler, cache, warmup y registradores de diagnóstico;
  se cierra junto con `AppScreenSessionManager` al desmontar la raíz.
- `AppScreenSessionManager` cancela el scope de la pantalla anterior cuando
  cambia el destino.
- `AppExecutionState` es un `ViewModel` asociado a `MainActivity`. Mantiene en
  memoria el namespace, la progresión individual, el estado de copa y el
  controlador de audio durante una recreación por cambio de configuración. Al
  terminar la Activity se libera el controlador de audio con `onCleared()`.
- `AppExecutionState` no usa `SavedStateHandle` ni almacenamiento externo. Una
  nueva Activity sin un `ViewModelStore` retenido crea una instancia nueva con
  valores iniciales y otro namespace.
- `AppExecutionStateBoundary` agrupa la composición Compose con ese namespace.
  `rememberSaveable` y `rememberSaveableStateHolder` restauran navegación,
  configuración, overlays y estado de pantallas durante una recreación de
  Activity en la misma ejecución. El namespace nuevo cambia las claves de
  composición e impide restaurar esos valores desde el Bundle de otra
  ejecución.
- `AppRuntime` y `AppScreenSessionManager` pertenecen a la composición raíz y
  se reconstruyen al recrear Activity. `GodotGameHostProcess` conserva un único
  bridge y una única instancia del engine por proceso. Al recrear Activity,
  `MainActivity` reancla el mismo bridge y su superficie; la sesión activa no
  se cancela ni vuelve a emitir `START`. Los resultados recibidos sin una UI
  enlazada esperan a que la nueva composición registre su callback.
- Al terminar la Activity, el host descarta la sesión activa y desconecta la
  Activity; mantiene el engine de proceso sin partida para que una nueva
  Activity del mismo proceso lo reutilice. `AppExecutionState.onCleared()` y
  el namespace de Compose hacen que esa ejecución nueva empiece con valores
  iniciales. La muerte del proceso reinicia también el singleton de Godot.
- La Activity declara `orientation`, `screenSize`, `smallestScreenSize` y
  `screenLayout` como cambios manejados; reenvía la nueva configuración a
  Godot y Compose.

**Producto:** cada ejecución nueva empieza con valores nuevos y no conecta
persistencia. `IndividualProgressStore` permanece como interfaz para una
decisión futura.

**Técnica:** el `ViewModel` conserva el estado de ejecución entre recreaciones
de Activity, pero su namespace y sus datos no se restauran tras crear un
proceso nuevo. No se conecta DataStore, SharedPreferences, base de datos ni
backend.

## Flujos principales

1. La intro prepara la composición y, al terminar, `startAfterIntro()` mueve el
   audio a HOME.
2. HOME expone el mapa individual, la configuración multijugador y el overlay
   INFO. Aunque existen `STORE` y el overlay `LOGIN`, la composición de
   producción configura `showSideUtilities = false`, así que los botones
   TIENDA y GUARDAR no aparecen y no hay entrada de usuario visible a ellos.
   STORE sólo se inicia por la ruta diagnóstica/de prueba; LOGIN queda sin
   disparador de producción.
3. El mapa individual carga shell y contenido, permite seleccionar un lugar y
   un nivel válido, y emite una ruta `AppRoute.Gameplay`.
4. Gameplay inicia el host Godot bajo demanda. Un resultado individual vuelve
   al mapa; un resultado válido de copa inicia directamente la ronda siguiente
   y el último resultado vuelve a MULTIPLAYER_SETUP.
5. Back cierra primero un overlay; durante gameplay cancela la copa activa y
   vuelve a HOME; en los demás destinos usa el back stack.

## Fuentes

- [MainActivity.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/MainActivity.kt)
- [AppScreenHost.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/ui/home/AppScreenHost.kt)
- [AppNavigator.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/navigation/AppNavigator.kt)
- [AppRoute.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/navigation/AppRoute.kt)
- [AppScreenSessionManager.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/navigation/AppScreenSessionManager.kt)
- [AppRuntime.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/runtime/AppRuntime.kt)
- [AppExecutionState.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/runtime/AppExecutionState.kt)
- [GodotGameplayHost.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/ui/home/GodotGameplayHost.kt)
- [AppExecutionStateRestorationTest.kt](../app/src/androidTest/java/mx/tec/a01739511/aprendizajevial/core/runtime/AppExecutionStateRestorationTest.kt)
- [AppExecutionActivityRecreationTest.kt](../app/src/androidTest/java/mx/tec/a01739511/aprendizajevial/core/runtime/AppExecutionActivityRecreationTest.kt)

## Referencias Android

- [Guardar el estado de UI](https://developer.android.com/topic/libraries/architecture/views/saving-states-views): compara `ViewModel`, estado de instancia y almacenamiento persistente, incluidos sus límites de lifecycle.
- [Cambios de configuración](https://developer.android.com/guide/topics/resources/runtime-changes): describe el uso de estado retenido para mantener una experiencia coherente al recrear una Activity.
