# Límite Android–Godot

Esta página registra el contrato Android actual, el comportamiento del SDK
Godot 4.7.2 usado por ese límite y las incompatibilidades informadas por el
agente propietario del Framework Godot. No acredita el contenido ni la
procedencia del PCK incluido en Android.

## Responsabilidades

Android conserva navegación, contexto, sesión, cancelación, validación de
resultado y siguiente destino. Godot recibe `START`, presenta el juego y emite
un resultado terminal. `GodotGameHostProcess` evita crear un segundo host
lógico en el mismo proceso; `GodotGameHost` reemplaza la escena activa y libera
la anterior.

El motor se inicializa sólo cuando `GAMEPLAY` se compone. Mapa, popup y setup
no crean el bridge Godot. La superficie de render se monta en Compose
mediante `AndroidView` cuando está disponible.

## Protocolo observable

`GODOT_CONTRACT_VERSION` es `1`. Android → Godot usa el signal
`start_game` con:

- `protocol_version`, `type=START`, `session_id`, `game_id`;
- `flow`, `mode`, `place_id`, `level`, `difficulty`;
- `current_round`, `total_rounds`, `seed` y `active_players`.

Godot → Android entra por el método `publishResult`. El payload debe contener
`protocol_version`, `type`, `session_id`, `game_id`, `points` y, para `ERROR`,
`error_message`. Los estados terminales son `COMPLETED`, `CANCELLED` y `ERROR`.

El bridge ignora payloads mal formados. El host además rechaza versión
incorrecta, sesión o juego ajenos, duplicados, mensajes después de cancelación
y callbacks tardíos. `CANCELLED` no lleva puntos; `ERROR` requiere mensaje.


La evidencia JVM focalizada cubre un `START` válido con carga lazy, rechazo de
versión incompatible y `gameId` no registrado sin llamar al bridge, y rechazo
de sesiones o juegos ajenos sin consumir la sesión activa. También cubre una
sola entrega para `COMPLETED`, `CANCELLED` y `ERROR`, incluyendo duplicados y
callbacks posteriores. La prueba de UI verifica la superficie Godot detrás del
overlay temporal y las salidas de cada flujo.

## Lifecycle Android

`GodotGameHostProcess` es dueño de un único `GodotGameHost`, bridge, plugin y
contenedor de render durante la vida del proceso. El bridge usa
`applicationContext` para el contenedor y mantiene una referencia mutable a la
Activity actual.

La Activity declara `orientation|screenSize|smallestScreenSize|screenLayout`
en `configChanges`; `MainActivity.onConfigurationChanged()` pasa el cambio al
engine. En una recreación de Activity, `MainActivity.onDestroy()` pausa la
entrega y llama `Godot.onDestroy(bridge)` para retirar el host antiguo. No
cancela la sesión ni elimina el propietario del proceso. La nueva Activity
enlaza su referencia al mismo bridge y vuelve a llamar `onInitRenderView`, que
puede devolver el contenedor ya creado; el bridge adopta ese retorno. Así se
conservan plugin, router, callback de sesión y superficie, y el `START` de la
misma ruta se reconoce por su `sessionId` sin reenviarse.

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

La evidencia JVM prueba que una recreación preserva la sesión, no repite
`START`, encola callbacks durante el intervalo y entrega al listener nuevo. La
prueba instrumentada `GodotHostActivityLifecycleIntegrationTest` recorre
`ActivityScenario.recreate()`, fin de Activity y nueva sesión usando un bridge
falso. Compila; no se ejecutó porque no había dispositivo conectado. Esa
prueba tampoco sustituye la comprobación del reanclaje del SDK Godot real en
un dispositivo.

## Registro actual y placeholder

`GodotGameRegistry.default()` registra los dos IDs del catálogo multijugador,
los `gameId` de los dos lugares individuales y el ID diagnóstico `tracer`.
Todos apuntan de forma lazy a `res://scenes/Tracer.tscn`; resolver el registro
no carga la escena. Una prueba de contrato exige que cada entrada seleccionable
y cada lugar individual resuelvan a esa escena temporal.
El host UI todavía muestra `GameplayPlaceholder` con overlay blanco y un botón
temporal. Por ello el Android observado demuestra el límite de integración y
el flujo de resultado, pero no demuestra gameplay educativo final dentro de
cada ID.

Este es el checkpoint que se clonará primero en iOS: conserva el host y el
placeholder que existen hoy, sin integrar el Framework ni minijuegos reales.
Android no presenta pantallas propias de recapitulación ni podio; la futura
actividad de Godot será responsable de administrar sus presentaciones completas.

## Compatibilidad con el Framework Godot

La revisión coordinada con su agente identificó el Framework Godot
`0.1.0-prototype`, cuya entrada tipada es
`ActivityHost.start_activity(ActivityConfig)`. No incluye un adaptador para el
protocolo Android v1 (`start_game`, `hostReady`, `publishResult`), ni se
confirmó el mapa de cada `gameId` a su escena real. Los dos IDs seleccionables,
los dos juegos individuales y el ID diagnóstico Android siguen apuntando a
`Tracer.tscn`.

También hay dos datos de dominio que deben cerrarse al acordar ese adaptador:
Android envía `player_id`, `corner` y `team_id`, pero no nombre de jugador; su
`GameResult` no modela `passed`. El propietario de Godot debe confirmar si la
API final los requiere y cómo se traduce el resultado individual a la
progresión Android.

Para mantener este checkpoint acotado, Android conserva el protocolo v1 y su
PCK actual. No se añadió el Framework, escenas ni un PCK nuevo. El siguiente
gate de integración requiere un adaptador Godot compatible, selección real de
escena por ID, contrato de resultados/cancelación acordado y verificación del
PCK resultante desde Android.

## PCK empaquetado

El bridge declara `--main-pack res://godot/la-ciudad-paciente.pck`. La cabecera observada comienza con `GDPC`; esto solo confirma que el recurso
presente tiene la firma esperada del formato PCK en este snapshot.

El archivo
presente en Android es:

```text
app/src/main/assets/godot/la-ciudad-paciente.pck
```

En el snapshot inspeccionado mide 12,720 bytes y su SHA-256 es
`BA3FDC46CE6F15C9FE1999832FC93C1BDCE956B339B85C0E99ED5F201D699396`.
`:app:assembleDebug` pasó y el APK resultante contiene la entrada
`assets/godot/la-ciudad-paciente.pck` con el mismo tamaño y SHA-256 que el asset
fuente. `GodotPckAssetContractTest` la abre desde los assets de la app instalada
y verifica la ruta consumida por el bridge y la cabecera `GDPC`.

Esto prueba el empaquetado en este snapshot. Android no permite atribuir aquí
la procedencia, frescura ni el contenido interno del PCK; la validación de
generación y de inputs queda como pendiente de pipeline.

## Fuentes y pruebas

- [GodotGameContracts.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/gameplay/GodotGameContracts.kt)
- [GodotGameHost.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/gameplay/GodotGameHost.kt)
- [GodotAndroidEngineBridge.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/gameplay/GodotAndroidEngineBridge.kt)
- [GodotProtocolPlugin.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/gameplay/GodotProtocolPlugin.kt)
- [GodotGameplayHost.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/ui/home/GodotGameplayHost.kt)
- [GodotGameHostTest.kt](../app/src/test/java/mx/tec/a01739511/aprendizajevial/core/gameplay/GodotGameHostTest.kt)
- [GodotHostActivityLifecycleIntegrationTest.kt](../app/src/androidTest/java/mx/tec/a01739511/aprendizajevial/core/gameplay/GodotHostActivityLifecycleIntegrationTest.kt)
- [GodotGameplayHostContractTest.kt](../app/src/androidTest/java/mx/tec/a01739511/aprendizajevial/ui/home/GodotGameplayHostContractTest.kt)
