# Macrobenchmark del mapa individual

Este módulo mide recorridos controlados sobre `IndividualMapScreen`: arranque
frío, entrada al mapa, pan horizontal y vertical, zoom, pinch-zoom, cruce de
regiones y repetición con caché caliente. Todos usan
`FrameTimingMetric` contra la variante `:app:benchmark`, que hereda la
configuración de `release`, conserva el target no depurable y sólo cambia a la
firma debug para poder instalarlo localmente. La entrada fría también separa
el tiempo desde el toque de `Individual` hasta el shell y desde el shell hasta
la primera representación completa mediante `TraceSectionMetric`.

## Escenario reproducible

- Inicio `WARM` y `CompilationMode.None`.
- 10 iteraciones medidas.
- Apertura normal de la aplicación actual.
- Navegación con UI Automator mediante `home-individual`.
- Espera de `individual-map-shell` después de pulsar `Individual`.
- Medición separada de `individual-map-shell` a
  `individual-map-content-ready` en la entrada fría.
- Un swipe horizontal continuo sobre `individual-map-viewport`, desde un tercio
  a la derecha hasta un tercio a la izquierda del centro, con 120 pasos.
- `FrameTimingMetric` para los gestos y la carga visual.
- `StartupTimingMetric` para arranque frío.
- `TraceSectionMetric` para `mapEntryToShellFirstMs` y
  `mapShellToContentFirstMs`.

El escenario `pinchZoomWithPan`, abre los dedos un 60% en 60 pasos y
después realiza un pan horizontal corto de 120 pasos. Se mantiene separado del
escenario de pan para que cada regresión tenga una causa observable.

Los escenarios `coldStartToIndividualMap` y
`crossRegionBoundariesWithColdMapCache` usan `StartupMode.COLD`; el primero
incluye también `StartupTimingMetric`. `repeatedPanWithWarmMapCache` repite el
gesto dentro de la misma iteración para observar reutilización de contenido.

La salida de `coldStartToIndividualMap` debe contener las métricas
`mapEntryToShellFirstMs` y `mapShellToContentFirstMs`, además de
`timeToInitialDisplayMs`. La primera cubre la entrada desde el toque hasta la
aparición del shell; la segunda cubre exclusivamente la espera hasta
`individual-map-content-ready`. Los escenarios restantes reutilizan el mismo
contrato de espera de shell y contenido antes de medir pan, zoom, pan+zoom y
las variantes de caché fría/caliente.

No incluye otros gestos ni umbral de aprobación.

## Release y Baseline Profile

La variante `release` activa la optimización R8 mediante el bloque `optimization`
del módulo `app`. El perfil estático de arranque e interacción vive en
`app/src/main/baseline-prof.txt`; AGP lo compila en el artefacto final junto con
`androidx.profileinstaller`. Se mantuvo el perfil deliberadamente pequeño y
basado en clases propias del flujo crítico para evitar convertirlo en una lista
especulativa de métodos.

La generación automática con el plugin de Baseline Profile no se usa en este
repositorio porque la combinación actual AGP 9.3.1 + plugin 1.4.1 no registra
las extensiones esperadas por el plugin. El resultado equivalente de consumo
sí queda activo y verificable desde código fuente y artefacto.

Validación reproducible:

```powershell
.\gradlew.bat :app:assembleRelease --no-daemon
```

El APK resultante debe incluir `assets/dexopt/baseline.prof` y
`assets/dexopt/baseline.profm`, además de pasar por `minifyReleaseWithR8` y
`compileReleaseArtProfile`.

## Renderer reversible para diagnóstico (evidencia histórica)

El modo activo se declara en el `meta-data` de `app/src/main/AndroidManifest.xml`:

```xml
<meta-data
    android:name="mx.tec.a01739511.aprendizajevial.MAP_RENDERER_MODE"
    android:value="illustrated" />
```

El modo de producción observado es `illustrated`. `MapRendererFeatureFlags`
reconoce también `regional`, `raster` y `vector`; estos modos se conservan para
diagnóstico y pruebas mediante `rendererModeOverride`. La descripción anterior
de `raster` como modo normal pertenece al historial de este benchmark y no
debe usarse como fuente actual. El cambio de modo requiere recompilar y
reinstalar la variante; no cambia rutas, progreso ni datos del manifest del
mapa.

`IndividualMapScreenTest` valida `illustrated`, y las pruebas de interacción
consultan el tag de frame que corresponde al renderer seleccionado en el
manifest. `IndividualMapBaselineEvidenceTest` captura el flujo activo pero
reporta evidencia `INCONCLUSIVE` porque el renderer ilustrado no publica un
contador de bytes de bitmaps; no debe confundirse con una medición aceptada de
memoria.

## Ejecución

Desde `android/`, con un dispositivo físico conectado y desbloqueado:

```powershell
.\gradlew.bat :macrobenchmark:connectedBenchmarkAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=mx.tec.a01739511.aprendizajevial.macrobenchmark.IndividualMapPanMacrobenchmark#continuousPan"

# Pinch-zoom seguido de pan
.\gradlew.bat :macrobenchmark:connectedBenchmarkAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=mx.tec.a01739511.aprendizajevial.macrobenchmark.IndividualMapPanMacrobenchmark#pinchZoomWithPan"
```

Para una ejecución diagnóstica en emulador debe reconocerse explícitamente que
sus tiempos no representan hardware real:

```powershell
.\gradlew.bat :macrobenchmark:connectedBenchmarkAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=mx.tec.a01739511.aprendizajevial.macrobenchmark.IndividualMapPanMacrobenchmark#continuousPan" "-Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR"
```

Gradle guarda el JSON, el resumen y una traza Perfetto por iteración en:

```text
macrobenchmark/build/outputs/connected_android_test_additional_output/benchmark/connected/<device>/
```

## Línea base ilustrada verificada

Ejecución del 2026-09-30 con
`:macrobenchmark:connectedBenchmarkAndroidTest`: 7/7 escenarios aprobados,
10 iteraciones medidas por escenario, en `Tablet(AVD) - 16`, API 36,
2560 × 1600, densidad 320. El manifest declara renderer `illustrated`. Los
valores siguientes son P50/P90/P95/P99 en milisegundos:

| Escenario | Duración CPU por frame | Frame overrun |
| --- | --- | --- |
| Arranque frío y entrada | 36.2 / 67.8 / 86.9 / 169.3 | 37.2 / 91.2 / 139.6 / 395.5 |
| Pan horizontal | 28.7 / 45.6 / 51.6 / 67.5 | 22.6 / 46.1 / 53.6 / 70.3 |
| Pan vertical | 29.7 / 46.5 / 52.6 / 67.4 | 25.6 / 45.8 / 52.8 / 68.1 |
| Cruce de regiones, caché fría | 28.4 / 47.5 / 56.0 / 83.4 | 22.7 / 48.3 / 60.5 / 113.3 |
| Pinch y pan | 29.3 / 46.8 / 53.4 / 67.1 | 24.5 / 46.4 / 53.8 / 67.8 |
| Pan repetido, caché caliente | 28.5 / 47.9 / 56.5 / 83.4 | 22.3 / 47.6 / 58.3 / 106.6 |
| Zoom de entrada y salida | 28.8 / 45.6 / 52.1 / 65.9 | 23.2 / 45.1 / 51.9 / 66.5 |

En el arranque, `mapEntryToShellFirstMs` registró mínimo/mediana/máximo de
1320.0/2204.3/2833.4 ms; `mapShellToContentFirstMs`, 668.3/1162.7/1679.8 ms;
`timeToInitialDisplayMs`, 1424.5/1551.7/1766.6 ms.

Las métricas personalizadas `staticObjects*Count` dan cero en los escenarios
que las incluyen. Sus trazas pertenecen a `StaticObjectsTileRuntime`; la ruta
de producción `illustrated` usa `IllustratedMapTileRuntime`. Esos ceros indican
que no se observaron esas secciones de traza, no que el renderer activo haya
hecho cero trabajo de tiles. El macrobenchmark sí entrega `FrameTimingMetric`
y tiempos de entrada/contenido. La ejecución es una referencia de emulador,
no un gate ni una medición de hardware físico.

## Línea base inicial

Ejecución del 2026-09-15 en `Tablet(AVD)` (`sdk_gphone64_x86_64`), API 36,
2560 × 1600, densidad 320 y 60 Hz:

| Métrica | P50 | P90 | P95 | P99 |
| --- | ---: | ---: | ---: | ---: |
| `frameDurationCpuMs` | 31.2 | 35.6 | 37.4 | 41.0 |
| `frameOverrunMs` | 23.8 | 29.8 | 32.7 | 40.0 |

Frames por iteración: mínimo 259, mediana 260.5 y máximo 267. Las diez trazas
Perfetto quedaron registradas en el directorio de resultados indicado arriba.
La ejecución no registró `MAP_RENDERER_MODE`; por ello estas métricas no se
pueden asociar de forma fiable al modo `illustrated` que declara el manifest
actual.

Estos valores son una referencia reproducible del emulador y no constituyen un
gate, una meta de rendimiento ni evidencia representativa de un dispositivo
físico.

## Línea base de pinch-zoom con desplazamiento

Ejecución adicional del 2026-09-15 en `Tablet(AVD)` (`sdk_gphone64_x86_64`),
API 36, 2560 × 1600, densidad 320 y 60 Hz:

| Métrica | P50 | P90 | P95 | P99 |
| --- | ---: | ---: | ---: | ---: |
| `frameDurationCpuMs` | 26.9 | 41.6 | 45.1 | 57.5 |
| `frameOverrunMs` | 18.3 | 41.1 | 46.5 | 57.9 |

La ejecución tuvo 0 fallos y dejó diez trazas Perfetto. El resultado confirma
que la secuencia combinada es más exigente, pero esta medición agregada no
aisla un cuello de botella único con suficiente evidencia para cambiar el
renderer de forma segura; por ello este punto no introduce una optimización
especulativa. El diagnóstico detallado queda reservado para los siguientes
benchmarks y trazas. La ejecución no registró `MAP_RENDERER_MODE`, así que no
se atribuye al renderer `illustrated` que declara hoy el manifest.
