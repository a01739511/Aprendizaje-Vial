# Mapa y renderer

## Fuente del mapa

`IndividualMapConfiguration` construye la geometría vial individual a partir
de una copia recortada de `RoadMapScenes.union35TerraRectangularCity`. El mapa
queda en una cuadrícula de 19 columnas por 12 filas de celdas, con regiones de
8 × 8. El `worldTileGrid` usa tamaño de celda 1024 y el bundle ilustrado usa
tiles de 512 px, padding de 64 unidades y LOD de -4 a 0.

El manifest de capas declara frame vectorial, roads raster y objetos estáticos
data-driven. Esa descripción de capas es el contrato de composición; no
determina por sí sola el modo global elegido para la pantalla.

## Modos observados

`MapRendererFeatureFlags` reconoce cuatro valores:

| Valor | Comportamiento observado |
| --- | --- |
| `illustrated` | Dibuja overview y tiles ilustrados empaquetados, frame ilustrado y objetos estáticos; espera a que el viewport quede completo o asentado con tiles fallidos antes de declararlo listo. |
| `regional` | Usa repositorio de regiones, ensamblador y prefetch de la geometría vial. Puede mostrar roads antes de que todas las regiones terminen. |
| `raster` | Usa selección de tiles raster y `RoadMapRasterTileStore` con presupuesto de bytes. |
| `vector` | Mantiene la geometría completa como fallback/diagnóstico y no depende de la carga regional para mostrarla. |

Un valor ausente o desconocido cae a `regional`. `IndividualMapScreen` puede
recibir `rendererModeOverride` desde una prueba; en producción lee el metadata
del manifest.

## Renderer actual y evidencia

**Actual:** `android/app/src/main/AndroidManifest.xml` declara
`MAP_RENDERER_MODE=illustrated`. El código contiene el camino ilustrado y
test tags específicos (`individual-map-illustrated-tiles` y
`individual-map-illustrated-frame`). El asset manifest declara la versión
`individual-terra-illustrated-v4`.

La prueba de instrumentación valida el valor actual `illustrated`. Las pruebas
de interacción y evidencia seleccionan el tag del frame a partir del mismo
metadata del manifest; `IndividualMapLayerIntegrationTest` conserva `vector`
explícito porque verifica esa ruta de diagnóstico.

El bundle ilustrado está en
`app/src/main/assets/individual-map/tiles/illustrated/illustrated/`. Kotlin
declara la fuente runtime: raíz, versión, extensión, tamaño, padding y LOD en
`IllustratedMapTileBundle`; la pantalla usa esos valores para pedir overview,
frame y tiles. El JSON `illustrated-map-manifest.json` es metadato del bundle,
no entrada runtime. Cualquier actualización de assets debe mantener ambos
contratos sincronizados. `IllustratedMapBundleAssetContractTest` coteja sus
valores con las constantes, verifica que existan los 311 paths WebP y decodifica
el overview y una muestra por LOD. El lector `WorldMapManifestReader`
corresponde al formato separado de capas offline; el renderer ilustrado actual
no lo llama.

El manifest ilustrado declara LOD -4 a 0. Los manifests de bundles offline
roads/static-objects declaran LOD hasta 1; pertenecen a otro formato y no
contradicen el límite del renderer activo. El directorio ilustrado contiene
311 tiles WebP, `map-overview.webp` y el JSON (313 archivos, 39,048,202 bytes
en el bundle v4). La auditoría identificó 311 PNG con las mismas claves de tile,
pero ningún consumidor: el runtime solicita `IllustratedMapTileBundle.FILE_EXTENSION`
(`webp`), los índices no los nombran y ninguna herramienta los genera o carga.
Se retiraron los 311 PNG (42,848,423 bytes) tras una prueba instrumentada RED
que encontró exactamente esas copias en el APK. La prueba ahora exige que todo
archivo empaquetado en este bundle pertenezca al manifest o a los 311 paths
WebP calculados.

## Carga y readiness

El camino normal conserva el requisito de snapshot completo. Si todos los tiles
visibles quedan asentados pero alguno falla, el renderer no publica el snapshot
parcial: conserva el último viewport completo y deja que `map-overview.webp`
cubra las zonas sin tile. Con overview, frame, viewport y reveal listos, cambia
a `CONTENT_READY_WITH_FALLBACK` en vez de permanecer indefinidamente en
`CONTENT_LOADING`. Compose expone ese estado como "Mapa listo con vista
general". Un viewport posterior que carga completo reemplaza atómicamente el
snapshot y vuelve a `CONTENT_READY`. Si el overview o el frame fallan, esta
contingencia no finge que esos recursos están disponibles.

La fuente runtime sigue siendo `IllustratedMapTileBundle`, sin cambiar el lector
ni el formato de los assets. El contrato instrumentado de assets sigue
comprobando la paridad con el JSON y el inventario del paquete. El lector
`WorldMapManifestReader` no participa en el renderer ilustrado; migrar a lectura
runtime del JSON agregaría una ruta de fallo nueva sin beneficio funcional en
este checkpoint.

La evidencia `IndividualMapBaselineEvidenceTest` captura mapa completo y zoom
máximo, y clasifica como `INCONCLUSIVE` la ejecución ilustrada porque no hay
telemetría de bytes de los bitmaps WebP activos. No atribuye al renderer activo
el contador de memoria del frame bitmap antiguo. Para tiempos de frame y
entrada al mapa se usa el macrobenchmark configurado para `:app:benchmark`;
los resultados del emulador siguen sin constituir un gate de hardware.

## Places y geometría

Los lugares se superponen como datos de interacción sobre el mapa y no mueven
la geometría. La fuente canónica actual es
[IndividualPlaceManifest.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/core/places/IndividualPlaceManifest.kt).
Los bounds vigentes se repiten en [screens-flows.md](screens-flows.md).

## Fuentes y pruebas

- [MapRendererFeatureFlags.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/ui/home/map/MapRendererFeatureFlags.kt)
- [IndividualMapConfiguration.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/ui/home/map/IndividualMapConfiguration.kt)
- [WorldMapTiles.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/ui/home/map/WorldMapTiles.kt)
- [WorldMapManifestReader.kt](../app/src/main/java/mx/tec/a01739511/aprendizajevial/ui/home/map/WorldMapManifestReader.kt)
- [IndividualMapLayerIntegrationTest.kt](../app/src/androidTest/java/mx/tec/a01739511/aprendizajevial/ui/home/IndividualMapLayerIntegrationTest.kt)
- [IndividualMapViewportIntegrationTest.kt](../app/src/androidTest/java/mx/tec/a01739511/aprendizajevial/ui/home/IndividualMapViewportIntegrationTest.kt)
- [C4MapInteractionIntegrationTest.kt](../app/src/androidTest/java/mx/tec/a01739511/aprendizajevial/ui/home/C4MapInteractionIntegrationTest.kt)
- [IllustratedMapBundleAssetContractTest.kt](../app/src/androidTest/java/mx/tec/a01739511/aprendizajevial/ui/home/map/IllustratedMapBundleAssetContractTest.kt)
- [IllustratedMapViewportPublicationTest.kt](../app/src/test/java/mx/tec/a01739511/aprendizajevial/ui/home/map/IllustratedMapViewportPublicationTest.kt)
- [MapRendererFeatureFlagsTest.kt](../app/src/test/java/mx/tec/a01739511/aprendizajevial/ui/home/map/MapRendererFeatureFlagsTest.kt)
- [WorldMapManifestReaderTest.kt](../app/src/test/java/mx/tec/a01739511/aprendizajevial/ui/home/map/WorldMapManifestReaderTest.kt)
