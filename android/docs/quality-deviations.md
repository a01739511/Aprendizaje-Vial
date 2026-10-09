# Pruebas, accesibilidad, privacidad y desviaciones

## Evidencia de pruebas

| Nivel | Qué cubre en Android | Fuentes representativas |
| --- | --- | --- |
| Unitario | navegación, progreso, copa, contratos de juego, política responsive, mapa y caches | `app/src/test/...` |
| Compose/instrumentado | Activity, destinos, popup, mapa, viewport, gameplay host y geometría | `app/src/androidTest/...` |
| Macrobenchmark | arranque, entrada al mapa, pan, zoom, pinch, regiones y cache | `macrobenchmark/...` |
| Lint/build | configuración estática y empaquetado debug/release | tareas Gradle |

### Baseline del checkout `main@fe300b1` (2026-09-30)

| Comando | Resultado | Evidencia |
| --- | --- | --- |
| `testDebugUnitTest` | PASS | 92 archivos de pruebas unitarias; BUILD SUCCESSFUL. |
| `lintDebug` | PASS | BUILD SUCCESSFUL. |
| `assembleDebug` | PASS | BUILD SUCCESSFUL. |
| `connectedDebugAndroidTest` | FAIL | En `Tablet(AVD)`, API 36, 2560 × 1600, 320 dpi; tarea agregada ejecuta `:app` y `:macrobenchmark`. |

En `:app`, 5 de 56 pruebas instrumentadas fallaron: cuatro esperan tags o
interacciones del renderer por capas mientras producción declara `illustrated`,
y una exige el valor `regional` en el manifest. En `:macrobenchmark`, las 7
pruebas fallaron porque la tarea agregada intentó ejecutar la variante `debug`,
que Android rechaza por ser `DEBUGGABLE`; la tarea configurada para benchmark es
`:macrobenchmark:connectedBenchmarkAndroidTest`. Por lo tanto, el fallo del
benchmark agregado no caracteriza el rendimiento del renderer. No había un
dispositivo físico conectado durante el baseline.

El macrobenchmark histórico del 2026-09-15 también se ejecutó en un emulador
Tablet API 36. No documenta el modo del renderer, así que sus métricas no se
atribuyen a `illustrated` ni a otro modo actual. Ninguno de esos resultados es
un gate ni representa un dispositivo físico. La matriz física y los umbrales de
release siguen sin estar definidos en Android.

### PS-12 — renderer, assets y rendimiento (2026-09-30)

Las pruebas instrumentadas ahora validan el renderer `illustrated` que declara
el manifest; los tests de interacción resuelven el tag del frame según ese
modo. La prueba de assets coteja constantes y manifest y abre los 311 tiles
WebP empaquetados. Verificación post-PS-12: 405/405 unitarias, 68/68
instrumentadas y 7/7 pruebas de macrobenchmark aprobadas con la tarea
`:macrobenchmark:connectedBenchmarkAndroidTest` (10 iteraciones cada una). La
validación revisó 16 Markdown, pasó 7/7 pruebas del validador y generó Dokka.
Los resultados de rendimiento y sus límites están en
[macrobenchmark/README.md](../macrobenchmark/README.md).

La prueba diagnóstica de mapa completa mapa, gestos y capturas, pero reporta
`INCONCLUSIVE` únicamente porque no existe telemetría de memoria del renderer
ilustrado. No reutiliza los bytes del renderer bitmap anterior.

### PS-15 — limpieza de recursos Android (2026-09-30)

La prueba del bundle ilustrado detectó 311 PNG empaquetados sin consumidor; se
retiraron y el contrato instrumentado pasó a exigir sólo los 311 WebP, el
overview y el manifest. `lintDebug` detectó 21 IDs `UnusedResources` que
coincidían con recursos sin referencias Android; se retiraron 27 archivos y
ocho colores de plantilla. El test de recursos pasa 2/2: los IDs retirados no
existen en el APK y el launcher aún usa `ic_launcher_circle_safe`. El lint
posterior reporta cero `UnusedResources`; conserva otros avisos estáticos que
no implican recursos huérfanos y se revisan en PS-16.

### PS-16 — privacidad, límites de launch y release (2026-09-30)

`AndroidBackupContractTest` falló primero en 3/3 comprobaciones: backup estaba
permitido y los dos XML eran plantillas vacías. El manifest ahora declara
`allowBackup=false`; las reglas legacy y las reglas modernas excluyen todos
los dominios de almacenamiento tanto de cloud backup como de device transfer.
La clase focal pasa 3/3 en Tablet AVD API 36.

`MainActivity` sigue exportada únicamente como launcher y en orientación
`sensorLandscape`. `ActivityLaunchIntentPolicy` retira los extras propios de
la app en release antes de que se lean; conserva la acción y los datos del
Intent. La variante benchmark también es no depurable, pero conserva sus
diagnósticos mediante un permiso explícito de build type. La clase focal pasa
3/3.

`:app:assembleRelease`, `:app:assembleBenchmark` y `:app:lintRelease` pasan
con R8 activo. El APK release queda alineado y sin firmar. El APK benchmark se
firma con la clave debug local configurada para esa variante y `apksigner
verify` lo acepta; esa firma sólo corresponde al artefacto de prueba y no
configura una firma de distribución. Las advertencias nativas/deprecadas y
los hallazgos lint restantes se registran en
[build y release](build-assets-release.md).

La verificación integrada final de PS-16 pasa 409/409 pruebas unitarias y
80/80 instrumentadas en Tablet AVD API 36. `lintRelease` pasa con 198
hallazgos estáticos: cero `UnusedResources` y cero IDs de accesibilidad
revisados (`Accessibility`, `ContentDescription`, `Contrast`, `TouchTarget`,
`LabelFor`, `Speakable`, `TextSize`, `Typography` y `Focusable`).

## Accesibilidad observable

Compose usa `contentDescription`, `stateDescription`, roles implícitos,
`testTag` y `testTagsAsResourceId` en varias superficies: controles de música,
back, popup de lugar, niveles, mapa, gameplay y overlays. El
popup informa progreso y estado de cada nivel mediante semántica.

Los tests Compose/instrumentados verifican interacciones y semánticas de las
superficies cubiertas. El lint release no reporta hallazgos de las categorías
estáticas de accesibilidad examinadas; esto no demuestra el comportamiento de
un lector de pantalla.

**Pendiente:** no se ha ejecutado una revisión manual de TalkBack, orden de
foco, contraste, escala de texto y targets sobre un dispositivo físico. El
AVD API 36 no sustituye esa revisión en las cuatro clases de ventana del
contrato responsive.

## Privacidad y almacenamiento

- El manifest de la app no solicita permisos de red ni permisos de producto.
  El manifest release combinado incluye una permission auxiliar generada por
  una dependencia AndroidX para sus receivers dinámicos.
- El progreso de producción usa `InMemoryIndividualProgressStore`.
- El adaptador de `SharedPreferences` existe pero no está conectado al runtime
  observado.
- `AppExecutionState` conserva progreso, copa, audio y namespace sólo en un
  `ViewModel` de Activity. No usa `SavedStateHandle` ni almacenamiento externo;
  el namespace agrupa claves de Compose para descartar el Bundle al comenzar
  otra ejecución.
- No se identifica un cliente Android de backend en las fuentes revisadas; la
  única URL de producto observada se entrega a un navegador externo desde INFO.
- Release declara `allowBackup=false`. `backup_rules.xml` excluye todos los
  dominios de almacenamiento legacy y `data_extraction_rules.xml` los excluye
  de cloud backup y device transfer. `AndroidBackupContractTest` comprueba el
  manifest instalado y ambos formatos de reglas; véase la
  [guía oficial de Android Auto Backup](https://developer.android.com/identity/data/autobackup?hl=en).
- En release, `MainActivity` conserva sólo su función de launcher; la política
  de launch elimina los extras de app usados por diagnósticos y validación.
  Las pruebas de esa política se conservan en debug.
- INFO puede abrir el sitio de Fundación ADO mediante un navegador externo. El
  manifest no declara una API de red propia.

No se declara cumplimiento de un estándar de seguridad; esta página registra
solamente capacidades observables y pendientes.

## Desviaciones y riesgos abiertos

| ID | Estado observado | Riesgo | Dueño de resolución |
| --- | --- | --- | --- |
| Q-01 | Cerrado en PS-12: manifest y assertions de renderer prueban `illustrated`; las rutas de diagnóstico fuerzan su modo. | Sin discrepancia de autoridad entre manifest y pruebas focalizadas. | PS-12 |
| Q-02 | `AppExecutionState` conserva estado de sesión por ViewModel; `AppExecutionStateBoundary` aísla estado Compose saveable. | Cobertura focal demuestra namespace nuevo con estado fresco, restauración con el mismo namespace y retención del ViewModel en recreación Activity. | Cerrado en PS-04 |
| Q-08 | Corregido en PS-17: el proceso conserva el mismo engine/bridge/plugin; la Activity nueva se reancla y una recreación no cancela sesión ni duplica `START`. Al terminar, cancela una vez, vacía la sesión y deja el engine idle. Dos pruebas JVM pasan y la instrumentada compila. | El test `ActivityScenario.recreate()` no se ejecutó por falta de dispositivo conectado; falta confirmar el reanclaje con Godot 4.7.2 real en un dispositivo. | Validación física del checkpoint |
| Q-03 | Los dos juegos multijugador, los dos juegos de lugares individuales y el ID diagnóstico apuntan a `Tracer.tscn`; una prueba cubre su registro y la UI muestra el placeholder. | El flujo Android no demuestra gameplay educativo final. | Punto de integración Godot |
| Q-04 | PCK está presente, pero Android no prueba procedencia, frescura ni contenido interno. | Un APK puede consumir un paquete desactualizado. | Pipeline de paquete |
| Q-05 | Cerrado en PS-16: backup desactivado y todos los dominios excluidos de las reglas legacy, cloud y device transfer. | `AndroidBackupContractTest` cubre el manifest instalado y los dos XML. | PS-16 |
| Q-06 | Macrobenchmark actual de `illustrated` disponible en emulador; la ejecución histórica de 2026-09-15 no registra renderer y los contadores `staticObjects*` actuales son cero. | No define aceptación ni rendimiento de hardware físico; los contadores en cero no miden el camino ilustrado. | Performance/release |
| Q-07 | No se encontró inventario Android de licencias y procedencia de assets. | No puede confirmarse desde Android la licencia o titularidad de todos los recursos. | Inventario de assets |
| Q-09 | Cerrado en código: un viewport asentado con tiles fallidos conserva el último snapshot completo, usa el overview en los huecos y publica `CONTENT_READY_WITH_FALLBACK`; no acepta snapshot parcial. La prueba focal pasa 3/3 para fallo asentado, reemplazo completo y carga pendiente. | `:app:assembleBenchmark` pasa. El director reporta el flujo normal sin regresiones en dispositivo físico; no se forzó allí una falla de asset. La contingencia presupone que overview y frame cargaron. | Robustez del mapa |
| Q-10 | Cerrado como contrato de mantenimiento: `IllustratedMapTileBundle` es la autoridad runtime; el JSON es metadato del bundle y el contrato instrumentado exige paridad e inventario. `WorldMapManifestReader` pertenece a otro formato y no participa en este renderer. | Las actualizaciones deben cambiar y verificar juntos constantes, JSON y assets; no se agrega lectura runtime que abra una nueva ruta de fallo. | Contrato ilustrado de assets |
| Q-13 | Cerrado en PS-15: los 311 PNG duplicados del bundle ilustrado y los 21 IDs Android `UnusedResources` fueron retirados tras verificar que no había consumidores; el icono activo y los colores ADO usados permanecen. | Las pruebas de bundle/recurso enumeran el contenido empaquetado relevante; lint no reporta recursos sin uso. | PS-15 |
| Q-14 | No hay verificación manual de TalkBack, foco, contraste, targets y escala de texto sobre hardware físico. | Lint y AVD no demuestran accesibilidad percibida en dispositivos representativos. | Revisión de accesibilidad Android |
| Q-15 | El código Android mantiene estado propio efímero, pero no se inspecciona la persistencia interna del PCK. | No se puede certificar desde este alcance que todo minijuego descarte sus datos al reiniciar el proceso. | Contrato del juego / propietario del PCK |
| Q-16 | Diferido por decisión del director: el APK release permanece sin firmar y el APK benchmark usa la clave debug local. | La publicación Android requerirá definir y configurar una firma; esto no bloquea la clonación iOS. | Release Android, antes de publicar |
| Q-17 | La dependencia Godot agrega un `FileProvider` no exportado con rutas amplias (`files-path`, `external-path` y `external-files-path`); no se encontró un call site de `getUriForFile` en código app. | La necesidad de esas rutas debe cotejarse con la versión de Godot antes de ampliar distribución o cambiar la dependencia. | Revisión de integración Android–Godot |
| Q-18 | La API `ActivityHost.start_activity(ActivityConfig)` del Framework Godot `0.1.0-prototype` no incluye un adaptador Android protocolo v1; el mapping de `gameId` a escenas no está definido. Android tampoco envía nombre de jugador ni modela `passed` en `GameResult`. | No se puede conectar el Framework al host actual ni certificar selección y progreso individual hasta acordar esos campos y los mensajes terminales. | Integración Godot–Android después de fijar v1 |

## Límites de esta entrega

PS-02 fue documentación. PS-04 añade el `ViewModel` efímero y sus pruebas para
delimitar estado por ejecución, estado saveable de Compose, Activity y host.
PS-12 corrige assertions/pruebas y documentación sin cambiar renderer, reglas
de presentación, assets o PCK. No conecta persistencia externa. El CI en
`.github/` y la procedencia de fuentes de Godot están fuera del alcance de
escritura aprobado; este registro no valida esos sistemas.

PS-13 añade pruebas de entrada al intro, callback de finalización, wrappers de
acción/SFX y política de música por destino. El canvas ahora absorbe los toques
mientras cubre el HOME precargado. No cambia el arte ni la duración normal. La
prueba C7 combinada ya no asume que el renderer ilustrado consume el retardo
diagnóstico del loader de capas anterior; ahora caracteriza las navegaciones y
gestos que realmente ejecuta. La procedencia audiovisual y el alcance de
reducción de movimiento quedan como pendientes Q-11 y Q-12.

PS-16 cierra la política Android de backup y evita que builds release acepten
extras de diagnóstico en la Activity exportada. No cambia almacenamiento de
runtime ni contenido del PCK. El boundary de backup se verifica en API 36; la
inspección del PCK, su persistencia interna y su procedencia quedan fuera de
este alcance.

PS-17 separa el lifecycle de Activity del engine Godot de proceso. Una
recreación reusa el bridge, plugin, router y contenedor, conserva la sesión,
pausa callbacks y los entrega al listener nuevo al reanudar. El fin de la
Activity abandona la sesión y retira su referencia sin crear un segundo engine
si el proceso continúa. La Activity también reenvía los cambios de tamaño y
orientación que el manifest declara manejados. El contrato JVM pasó primero
por RED (métodos de lifecycle ausentes) y luego GREEN (2 pruebas nuevas); el
test instrumentado se compiló, pero no se ejecutó porque `adb devices -l` no
mostró ningún dispositivo. PS-17 no cambia protocolo v1, PCK, escenas ni
Framework Godot.

El ajuste posterior al plan aplica la decisión del director sobre movimiento:
el fondo móvil queda estático en `AnimationProfile.OFF` y conserva su ciclo
actual en `FULL` y `REDUCED`; intro y fade de HOME mantienen sus tiempos fijos.
El checkpoint de clonación ya no incluye pantallas Android de recapitulación ni
podio; su presentación queda dentro del host de juego futuro.
La firma de distribución se difiere y no forma parte del gate de clonación iOS.

## Riesgos de audio y movimiento

| ID | Estado observado | Riesgo | Dueño de resolución |
| --- | --- | --- | --- |
| Q-11 | Los dos recursos de audio de producción están identificados y tienen hash; Android no contiene autor, origen, licencia ni archivo fuente observable. | No puede demostrarse autorización para usar o redistribuir la pista y el sample. | Inventario audiovisual/release |
| Q-12 | Cerrado para este checkpoint: intro y fade de HOME conservan sus tiempos; el fondo móvil queda estático con `AnimationProfile.OFF` y conserva el ciclo actual en `FULL` y `REDUCED`. Las pantallas Android de recapitulación y podio se eliminaron del flujo de clonación. | El contrato está definido; verificar el APK actualizado en dispositivo durante la revisión manual. | Ajuste Android posterior al plan / revisión física |

## PS-18 — checkpoint Android para clonación iOS (2026-10-01)

Se retiraron las pantallas Android de recapitulación y podio, las fases y los
modelos que sólo sostenían esas presentaciones, sus recursos exclusivos, sus
pruebas de presentación y la herramienta que convertía su arte. Se conservó la
ilustración J1 que también utiliza el selector multijugador. La copa valida
resultados de cada ronda, avanza directamente al minijuego siguiente y al
terminar vuelve a `MULTIPLAYER_SETUP`; Android no calcula un marcador acumulado.
El contrato de Godot ahora cubre todos los IDs del catálogo seleccionable:
comparten la escena tracer temporal hasta integrar sus escenas reales. El host,
el protocolo v1, el PCK y la superficie blanca temporal siguen siendo el
contrato actual.

La prueba `GameplayReturnPolicyTest` primero falló en sus dos expectativas de
retorno multijugador porque la política todavía dirigía a `PODIUM`; después del
cambio de ruta pasó. Las pruebas de `CupFlowController` y contratos de copa
verifican el avance inmediato, el término sin fase de presentación, el rechazo
de resultados ajenos o tardíos y la cancelación. La suite completa pasó **404
pruebas en 96 suites**, con cero fallos, errores o pruebas omitidas. También
pasaron `:app:compileDebugAndroidTestKotlin`, `:app:lintDebug` (cero errores y
advertencias) y `androidDocs`. El validador aceptó los 18 archivos Markdown,
sus siete pruebas pasaron y Dokka generó la referencia HTML.

`:app:assembleDebug` generó
`app/build/outputs/apk/debug/app-debug.apk` (414,454,438 bytes, SHA-256
`8778FFEC52C96420902BA03815E8F26AC0969ABCE9391976CC701E8002856281`). Es un
APK debug local, no firmado para distribución. En la verificación de
`adb devices -l` no había un dispositivo conectado: el test instrumentado de
lifecycle sólo se compiló y este APK aún requiere la comprobación física del
director. La limpieza queda automatizada por las pruebas de rutas, copa e
inventario de recursos; `file-inventory.md` conserva el detalle de artefactos
retirados y retenidos.
