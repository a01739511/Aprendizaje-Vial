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

## Renderer reversible para diagnóstico

El modo activo se declara en el `meta-data` de `app/src/main/AndroidManifest.xml`:

```xml
<meta-data
    android:name="mx.tec.a01739511.aprendizajevial.MAP_RENDERER_MODE"
    android:value="raster" />
```

Los valores válidos son `regional`, `raster` y `vector`. `raster` es el modo
normal; genera fuera del hilo de UI únicamente los
tiles visibles, usa niveles de resolución potencia de dos, halo de una celda,
caché LRU por bytes y publica sólo frames completos; `vector` desactiva
solicitudes regionales y conserva el mapa vectorial completo como fallback. El
cambio sólo requiere recompilar/reinstalar la variante y no
modifica rutas, progreso ni datos de mapa. La pantalla también acepta el
override `rendererModeOverride` para pruebas instrumentadas sin editar el
manifest.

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

## Línea base inicial

Ejecución del 2026-09-15 en `Tablet(AVD)` (`sdk_gphone64_x86_64`), API 36,
2560 × 1600, densidad 320 y 60 Hz:

| Métrica | P50 | P90 | P95 | P99 |
| --- | ---: | ---: | ---: | ---: |
| `frameDurationCpuMs` | 31.2 | 35.6 | 37.4 | 41.0 |
| `frameOverrunMs` | 23.8 | 29.8 | 32.7 | 40.0 |

Frames por iteración: mínimo 259, mediana 260.5 y máximo 267. Las diez trazas
Perfetto quedaron registradas en el directorio de resultados indicado arriba.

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
benchmarks y trazas.
