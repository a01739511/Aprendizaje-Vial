# Inventario del árbol Android

Este inventario cubre el árbol fuente `android/`: runtime, tests,
configuración, documentación, tooling y contenido del APK. Los manifests y
catálogos son la enumeración autoritativa para los assets que se cargan por
rutas dinámicas; una búsqueda textual aislada no demuestra que un tile esté
huérfano.

## Clasificación exhaustiva por raíz y source set

| Raíz o regla de path | Clasificación y consumidor | Evidencia/actualización |
| --- | --- | --- |
| `app/src/main/java/**` | Código Android de producción: core, navegación, runtime, pantallas, renderer, host y tema. | [Catálogo de sistemas](systems-contracts.md), `CONTRACTS.md`, tests unitarios e instrumentados por paquete. |
| `app/src/main/AndroidManifest.xml` | Declaración del componente launcher, orientación, icono, tema, modo del renderer y reglas de backup. | [Contrato de build/release](build-assets-release.md), `AndroidBackupContractTest`, tests de launcher, lifecycle, privacidad y renderer. |
| `app/src/main/res/**` | Recursos Android referenciados por `R`, themes, manifest o adaptadores de audio. Incluye iconos por densidad, vectores, strings, colores, reglas de backup y audio. | Manifest y uso `R.*`; `:app:lintDebug` PASS sin hallazgos `UnusedResources`. Revisar junto con cambios de IDs, manifest y pantallas. |
| `app/src/main/assets/individual-map/tiles/illustrated/illustrated/**` | Bundle ilustrado activo: manifest descriptivo, overview WebP y 311 tiles WebP. No contiene copias PNG de tiles. | `IllustratedMapTileBundle` y `IllustratedMapBundleAssetContractTest`: abre los 311 tiles y rechaza paths empaquetados fuera del manifest, overview y WebP calculados. |
| `app/src/main/assets/individual-map/tiles/roads/**` | Bundle de geometría vial offline con manifests, índices y tiles PNG. | Lo consumen rutas `regional`, `raster` y `vector` mediante resolución de paths; manifests, `WorldMapManifestReader`, `RoadMapRasterTileStore` y tests de bundle/provider. No borrar por no ser el renderer predeterminado. |
| `app/src/main/assets/individual-map/tiles/static_objects/**` | Bundle de objetos estáticos offline con catálogo, manifests, índices y tiles PNG. | Catálogo, `StaticObjectsTileRuntime`, stores de composición y contratos de mapa. Mantener sincronizadas las claves del índice y sus consumidores. |
| `app/src/main/assets/godot/la-ciudad-paciente.pck` | Artefacto opaco cargado por el bridge Android en `res://godot/la-ciudad-paciente.pck`. | `GodotAndroidEngineBridge` y `GodotPckAssetContractTest` comprueban ruta y firma en el APK. El contenido interno no se modifica ni audita aquí. |
| `app/src/test/java/**` | Pruebas unitarias de políticas, modelos, parsing, rutas, composición y lógica de pantalla. | `:app:testDebugUnitTest`; enlazar cada contrato con `traceability.md`. |
| `app/src/test/resources/**` | Fixtures de prueba, incluidos manifests válidos e inválidos. | `WorldMapManifestReaderTest` carga `map-manifest-v1.json`; conservar fixture y consumidor sincronizados. |
| `app/src/androidTest/java/**` | Pruebas de Compose/framework, Activity, lifecycle, recursos empaquetados, host Android, límites de launch/backup y recorridos integrados. | `:app:connectedDebugAndroidTest`; `AndroidBackupContractTest` y `AndroidLaunchIntentContractTest` validan manifest/políticas; las pruebas de assets inspeccionan el APK instalado. |
| `app/src/benchmark/**`, `macrobenchmark/**` | Manifest y recorridos de medición de rendimiento. | `:macrobenchmark:connectedBenchmarkAndroidTest` y [guía de macrobenchmark](../macrobenchmark/README.md). Sus carpetas `build/` son outputs locales regenerables. |
| `app/src/main/baseline-prof.txt` | Perfil base estático consumido por Android Gradle Plugin en builds optimizados. | [Build y release](build-assets-release.md), artefacto release y `androidx.profileinstaller`. El directorio vacío top-level `baselineprofile/` no configura el build actual. |
| `app/build.gradle.kts`, `build.gradle.kts`, `settings.gradle.kts`, `gradle/**`, `gradlew*`, `gradle.properties` | Configuración, wrapper y catálogo de versiones fijadas para build, tests y documentación. | Builds y tareas Android reproducibles; actualizar con una razón de compatibilidad y verificación. |
| `app/build/outputs/**` | APKs, informes lint, mapas R8 y reportes de tests generados localmente. | Ignorados y regenerables; el APK de prueba firmado con clave debug local no es un artefacto de distribución. |
| `app/.gitignore` | Exclusiones locales del módulo Android. | Mantenerlo coordinado con `.gitignore` raíz sin versionar caches o salidas de build. |
| `README.md` | Instrucciones de apertura Android Studio y comandos Gradle de entrada. | Entrada de la carpeta Android; enlaza al [índice de docs](README.md). |
| `tools/**` | Validadores y utilidades de preparación de recursos que se ejecutan explícitamente, no durante el build automático. | [README de herramientas](../tools/README.md), pruebas del validador Markdown y referencias de cada script. |
| `docs/**`, `app/src/main/java/**/core/CONTRACTS.md`, `macrobenchmark/README.md`, `tools/README.md` | Documentación mantenida junto a los sistemas y procesos Android. | [Índice canónico](README.md), matriz `traceability.md`, validador Markdown y Dokka. |
| `.qa-temp/**`, `map_full_content_frame_qa*.png` | Evidencia local de QA preexistente. Son archivos no versionados que se conservaron intactos durante PS-15. | No se limpian automáticamente. Revisar cada pieza y acordar destino antes de retirarla. |
| `local.properties` | Configuración de estación local, normalmente con la ubicación del SDK; ignorada por Git. | Se conserva y no se lee ni publica. |
| `.gradle/**`, `.kotlin/**`, `.idea/**`, `build/**`, `app/build/**`, `macrobenchmark/build/**` | Cachés, configuración local del IDE y outputs ignorados por Git, reproducibles o recreables en esta estación. | No pertenecen al source set publicado. La auditoría los deja intactos; los builds regeneran sus outputs. |

## Limpieza verificada en PS-15

Antes de limpiar, el bundle ilustrado contenía 311 archivos `.png` con el mismo
path relativo y nombre base que sus 311 equivalentes `.webp`. Esos PNG ocupaban
42,848,423 bytes. Producción fija `FILE_EXTENSION = "webp"`; el manifest define
311 tiles, y ningún cargador o script Android usa los PNG de ese bundle. Los
PNG de los bundles `roads` y `static_objects` pertenecen a otros formatos y se
conservan.

Una prueba instrumentada nueva falló en RED e informó 311 PNG empaquetados. Se
retiraron únicamente esos 311 paths. En GREEN, `IllustratedMapBundleAssetContractTest`
comprueba los archivos reales del APK contra el manifest, el overview y los
311 paths WebP calculados. La clase completa pasó 2/2 en Tablet AVD API 36. El
En ese checkpoint el bundle quedó con 313 archivos y 25,332,852 bytes: tiles
WebP, overview WebP y manifest JSON. El bundle v5 actual ocupa 40,039,278 bytes
tras aplicar el mapa final. La reducción de bytes fuente de PS-15 fue
42,848,423; no implica el mismo delta en el APK comprimido.

`lintDebug` señaló además 21 IDs `UnusedResources`. Se buscaron referencias en
manifest, XML, código, carga dinámica, tests y scripts; no había consumidor en
Android. Una prueba instrumentada RED confirmó que los 21 seguían en la tabla
de recursos instalada. Se retiraron 27 archivos de recursos (familias de icono
launcher antiguas, vectores y arte sin referencia) y ocho colores de plantilla;
se conservó `ic_launcher_circle_safe` y la paleta de siete colores ADO que usan
los vectores activos. La prueba GREEN confirma que los 21 IDs ya no se
empaquetan y que el launcher conserva el icono configurado. Pasó 2/2 en Tablet
AVD API 36; el lint posterior pasa sin findings `UnusedResources`.

## Decisiones de retención

- Se conservaron los bundles `roads` y `static_objects`: los modos renderer
  `regional`, `raster` y `vector` siguen soportados por código y pruebas. Que
  `illustrated` sea el modo declarado en el manifest de producción no demuestra
  que aquellos archivos sean huérfanos.
- Se conservó el PCK y su contrato Android. Esta auditoría sólo verifica su
  ruta y presencia en el paquete; no inspecciona su contenido interno.
- Se conservaron `ExampleUnitTest` y `ExampleInstrumentedTest` como smoke tests
  mínimos del runner local y del contexto instalado. No cuentan como evidencia
  de comportamiento de producto.
- `baselineprofile/` sólo contiene directorios vacíos; el perfil consumido está
  en `app/src/main/baseline-prof.txt`. La carpeta vacía no pertenece a Git y
  no cambia el paquete.
- Los 16 archivos de `.qa-temp/` y las tres capturas raíz de QA quedaron
  intactos. Los caches y outputs ignorados se clasifican como datos locales
  regenerables, no como fuente Android pendiente de limpieza.

No quedan candidatos de producción Android sin clasificar en este checkpoint.
Al añadir assets dinámicos, declararlos en su manifest/catálogo y actualizar
la prueba que enumera el contenido empaquetado correspondiente.

## Limpieza de pantallas Android para el checkpoint de clonación

Se retiraron por completo las pantallas Android de recapitulación y podio, sus
rutas y fases de presentación, los modelos de standings/timing, el catálogo de
personajes del podio, sus pruebas y la herramienta de conversión de arte. Se
eliminaron los recursos que sólo servían a esas pantallas. El personaje J1 se
conservó con el nombre `player_character_j1.xml` porque también lo usa el
selector multijugador; los recursos de jugadores J2–J4 y marcos/bases
exclusivos del podio ya no tienen consumidor y se retiraron.

La copa conserva sólo la secuencia de rondas en Android: un resultado válido
inicia inmediatamente la ronda siguiente y el último devuelve a
`MULTIPLAYER_SETUP`. La cancelación conserva sus destinos documentados. Las
pruebas de inventario de recursos y `GodotGameRegistryContractTest` protegen la
ausencia de recursos de podio y el registro de todos los IDs seleccionables;
las pruebas de rutas y `CupFlowController` protegen la transición directa. Las
menciones restantes a recapitulación y podio describen su ausencia en el
checkpoint y el límite futuro de Godot.
