# Viewport y carga del mapa ilustrado

Responsable: feature del mapa individual de iOS. El paquete y su regeneración
siguen el contrato de [recursos ilustrados](illustrated-map-assets.md).

## Contrato y mantenimiento

El mundo mide 19 456 × 12 288 unidades. Las celdas base son de 1 024 unidades;
los tiles empaquetados aportan 512 px y 64 unidades de padding. La densidad de
pantalla se calcula como escala world→point × `displayScale`, antes de elegir
LOD −4…0. El selector aplica hysteresis 0.1 y avanza un nivel adyacente por
actualización. La transformación usa el centro del viewport, conserva el foco
del pinch, limita el zoom a la escala mínima que cubre el viewport y a 8, y
mantiene el centro del mundo cuando cambia el tamaño de la superficie.

El renderer conserva una instantánea completa mientras carga otra. Sólo publica
un nuevo conjunto cuando todos sus tiles visibles están disponibles; una falla
asentada conserva la instantánea anterior y el overview completo. Los estados
accesibles son `SHELL`, `CONTENT_LOADING`, `CONTENT_READY`,
`CONTENT_READY_WITH_FALLBACK` y `CONTENT_UNAVAILABLE`, con los rótulos Android
correspondientes. Un fallo del paquete muestra una acción nativa para reintentar
en vez de dejar la ruta vacía.

El cache LRU limita exclusivamente los tiles decodificados a 24 MiB. El overview,
frame, instantánea publicada y candidato pueden vivir fuera de ese cache; ese
presupuesto no es un límite de memoria total del proceso. El coordinador limita
a dos las cargas activas, encola visibles antes del prefetch y cancela las
solicitudes abandonadas. Cada solicitud tiene identidad propia: un resultado
obsoleto no publica y una cancelación no se comunica como falla de decode.
Image I/O decodifica inmediatamente en tareas fuera del hilo principal.

Los recursos nuevos usan `ContentFadeIn`: FULL 220 ms, REDUCED 110 ms y OFF
inmediato. La identidad estable impide repetir el reveal al volver a ver un tile.
Overview/roads ilustrados, tiles, sombra/frame y chrome mantienen ese orden. Las
carreteras ya están dibujadas dentro del arte Android copiado; no se genera una
capa de carreteras alternativa.

La entrada nativa usa UIKit dentro de SwiftUI porque iOS 15 no ofrece el foco de
pinch en `MagnificationGesture`. El bridge conserva el centroide de los dos dedos,
aplica deltas de pan en puntos y deja el estado en SwiftUI. No depende del modelo
de dispositivo. El marcador sintético de XCUITest sólo se habilita en DEBUG con
`--map-gesture-fixture`; no forma parte del catálogo ni de la interfaz normal.

Fuentes de referencia: Android `MapViewport.kt`, `WorldMapLodSelection.kt`,
`WorldMapTileSelectionController.kt`, `IllustratedMapTileRuntime.kt`,
`IndividualMapPresentationState.kt`, `IndividualMapLayerRevealPolicy.kt` y
`IndividualMapScreen.kt`, en `android/app/src/main/java/mx/tec/a01739511/aprendizajevial/ui/home`.
Para cambiar estos contratos, modificar primero el test conductual correspondiente
en `IndividualMapViewportTransformTests`, `IllustratedMapLODSelectionTests`,
`IllustratedMapTileSelectionTests` o `IllustratedMapTileRuntimeTests`.

## Perfil reproducible

`testMapProfileResponsiveViewportsAndBoundedTileCache` ejecuta el pipeline real
de bundle, decode y cache con viewports 640×360, 800×500 y 807×393; en cada uno
aplica escala 1, 2, 4 y 8, y densidad 3. No duplica assets en tests.
Registra duración inicial, coste síncrono de cada actualización del viewport,
tiempo hasta publicación completa, coste del cache, muestras de `phys_footprint`
durante carga y `getrusage(RUSAGE_SELF).ru_maxrss` del proceso XCTest.

```sh
xcodebuild test \
  -project 'ios/Aprendizaje Vial/Aprendizaje Vial.xcodeproj' \
  -scheme 'Aprendizaje Vial' \
  -destination 'platform=iOS Simulator,name=iPhone 17 Pro,OS=26.5' \
  -parallel-testing-enabled NO \
  '-only-testing:Aprendizaje Vial Tests/IllustratedMapTileRuntimeTests/testMapProfileResponsiveViewportsAndBoundedTileCache'
```

Medición del 5 de octubre de 2026, iPhone 17 Pro / iOS 26.5 simulado, build DEBUG:

| Medida | Resultado |
|---|---:|
| Carga inicial, hashes y decode | 131.51 ms |
| Actualización síncrona máxima de viewport | 0.518 ms |
| Máximo hasta conjunto completo | 116.68 ms |
| `phys_footprint` antes de cargar | 39 569 616 bytes |
| Máxima muestra de `phys_footprint` | 46 549 344 bytes |
| `ru_maxrss` del proceso de test | 644 497 408 bytes |
| Máximo coste de tiles en cache | 25 001 984 bytes |
| Presupuesto de tiles en cache | 25 165 824 bytes |

Estos datos miden el pipeline de decode/cache y el proceso instrumentado por
XCTest, con bibliotecas, app e infraestructura del simulador. Las muestras de
footprint no son un pico exhaustivo ni una medida de GPU; `ru_maxrss` sí es el
máximo RSS del proceso completo, sin atribuirlo exclusivamente al mapa. La
estimación raster inicial de 40.27 MiB documentada en la ronda de assets no es un
pico medido. Queda pendiente el perfil de render/GPU y memoria en dispositivos
físicos, así como la aceptación visual del director. El runtime iOS 15 no está
instalado; la prueba de WebP sigue ejecutada en iOS 26.5 y no verifica ese runtime.

El guardián automatizado exige carga fuera del hilo principal, publicación
completa y cache positivo dentro del presupuesto. Los tiempos son observaciones,
no umbrales de rendimiento arbitrarios que vuelvan inestables los tests.

## Gestos en teléfono y tableta

El test `HomeLaunchTests/testMapNativeGesturesPreserveWorldHitTargetInLandscape`
abre el mapa, espera `Mapa listo`, ejecuta pinch y pan nativos, comprueba que se
mueve el target y verifica que su tap se convierte al punto del mundo 9728,6144.
Se ejecuta en iPhone 17 Pro y en iPad Air 13-inch (M4), iOS 26.5. La geometría
de las tres fixtures anteriores se comprueba además en XCTest.

```sh
xcodebuild test \
  -project 'ios/Aprendizaje Vial/Aprendizaje Vial.xcodeproj' \
  -scheme 'Aprendizaje Vial' \
  -destination 'platform=iOS Simulator,name=iPad Air 13-inch (M4),OS=26.5' \
  -parallel-testing-enabled NO \
  '-only-testing:Aprendizaje Vial UI Tests/HomeLaunchTests/testMapNativeGesturesPreserveWorldHitTargetInLandscape'
```
